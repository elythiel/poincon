package xyz.martelle.poincon.sync

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate

private val Context.syncDataStore: DataStore<Preferences> by preferencesDataStore(name = "sync")

/** The last fetch's outcome, shown under the ticket. */
data class SyncStatus(val lastRunAt: Instant?, val problem: SyncProblem?) {
    companion object {
        val Never = SyncStatus(null, null)
    }
}

class SyncStatusStore(context: Context) {

    private val dataStore = context.applicationContext.syncDataStore

    val status: Flow<SyncStatus> = dataStore.data
        .map { prefs ->
            SyncStatus(
                lastRunAt = prefs[Keys.lastRunAt]?.let(Instant::ofEpochMilli),
                problem = decode(prefs[Keys.problem], prefs[Keys.detail]),
            )
        }
        .distinctUntilChanged()

    suspend fun record(at: Instant, problem: SyncProblem?) {
        dataStore.edit { prefs ->
            prefs[Keys.lastRunAt] = at.toEpochMilli()
            val (code, detail) = encode(problem)
            if (code == null) prefs.remove(Keys.problem) else prefs[Keys.problem] = code
            if (detail == null) prefs.remove(Keys.detail) else prefs[Keys.detail] = detail
        }
    }

    /** The latest ticket's day a « no new ticket » notice was already sent for, so it is sent once. */
    val staleNoticeFor: Flow<LocalDate?> = dataStore.data
        .map { prefs -> prefs[Keys.staleNoticeFor]?.let(LocalDate::parse) }
        .distinctUntilChanged()

    suspend fun markStaleNoticeSent(latest: LocalDate) {
        dataStore.edit { it[Keys.staleNoticeFor] = latest.toString() }
    }

    suspend fun clear() {
        dataStore.edit { it.clear() }
    }

    private fun encode(problem: SyncProblem?): Pair<String?, String?> = when (problem) {
        null -> null to null
        SyncProblem.Auth -> "auth" to null
        SyncProblem.Network -> "network" to null
        is SyncProblem.FolderMissing -> "folder_missing" to problem.folder
        is SyncProblem.Download -> "download" to problem.reason
        SyncProblem.Unknown -> "unknown" to null
    }

    private fun decode(code: String?, detail: String?): SyncProblem? = when (code) {
        null -> null
        "auth" -> SyncProblem.Auth
        "network" -> SyncProblem.Network
        "folder_missing" -> SyncProblem.FolderMissing(detail.orEmpty())
        "download" -> SyncProblem.Download(detail.orEmpty())
        else -> SyncProblem.Unknown
    }

    private object Keys {
        val lastRunAt = longPreferencesKey("last_run_at")
        val problem = stringPreferencesKey("problem")
        val detail = stringPreferencesKey("problem_detail")
        val staleNoticeFor = stringPreferencesKey("stale_notice_for")
    }
}
