package xyz.martelle.poincon.update

import android.content.Context
import android.content.pm.PackageInstaller
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import xyz.martelle.poincon.BuildConfig
import java.io.File
import java.io.IOException

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    class Available(val release: Release) : UpdateState
    data object Downloading : UpdateState
    data object Installing : UpdateState
    data class Failed(val problem: UpdateProblem) : UpdateState
}

sealed interface UpdateProblem {
    data object Network : UpdateProblem
    data class Refused(val refusal: ApkRefusal) : UpdateProblem
    /** The installer gave up or the user cancelled its prompt. */
    data object InstallAborted : UpdateProblem
    data class InstallFailed(val message: String?) : UpdateProblem
}

/** Checks the published releases and installs a newer one. Lives as long as the process. */
class UpdateManager(context: Context, private val scope: CoroutineScope) {

    private val appContext = context.applicationContext
    private val client = UpdateClient(BuildConfig.UPDATE_REPOSITORY)
    private val mutex = Mutex()
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)

    val state: StateFlow<UpdateState> = _state.asStateFlow()

    /** The debug build has its own id and key: releases cannot update it. */
    val enabled: Boolean = !BuildConfig.DEBUG

    val installedVersion: Version? = Version.parse(BuildConfig.VERSION_NAME)

    /** The newer release, if any; also published as [state]. */
    suspend fun check(): Release? = mutex.withLock {
        if (!enabled) return null
        _state.value = UpdateState.Checking
        val release = try {
            client.latestRelease()
        } catch (e: IOException) {
            _state.value = UpdateState.Failed(UpdateProblem.Network)
            return null
        }
        val installed = installedVersion
        val newer = release?.takeIf { installed == null || it.version > installed }
        _state.value = if (newer != null) UpdateState.Available(newer) else UpdateState.UpToDate
        newer
    }

    fun install(release: Release) {
        scope.launch {
            mutex.withLock {
                val apk = File(appContext.cacheDir, "updates/poincon-${release.version}.apk")
                _state.value = UpdateState.Downloading
                try {
                    apk.parentFile?.listFiles()?.forEach { it.delete() }
                    client.download(release, apk)
                } catch (e: IOException) {
                    _state.value = UpdateState.Failed(UpdateProblem.Network)
                    return@withLock
                }
                val refusal = ApkCheck.refusal(appContext, apk)
                if (refusal != null) {
                    apk.delete()
                    _state.value = UpdateState.Failed(UpdateProblem.Refused(refusal))
                    return@withLock
                }
                _state.value = UpdateState.Installing
                try {
                    UpdateInstaller.install(appContext, apk)
                } catch (e: IOException) {
                    _state.value = UpdateState.Failed(UpdateProblem.InstallFailed(e.message))
                }
            }
        }
    }

    fun onInstallFailed(status: Int, message: String?) {
        _state.value = UpdateState.Failed(
            if (status == PackageInstaller.STATUS_FAILURE_ABORTED) UpdateProblem.InstallAborted else UpdateProblem.InstallFailed(message),
        )
    }
}
