package xyz.martelle.poincon.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import java.io.File
import java.security.MessageDigest

/** Why a downloaded APK is refused. */
enum class ApkRefusal { NotAnApk, OtherApp, NotNewer, OtherKey }

/**
 * Gate before the installer: the APK must be this app, newer than the installed one, and signed with
 * exactly the same key. Android would refuse another key anyway; checking first gives a clear message
 * and never lets a tampered download reach the install prompt.
 */
object ApkCheck {

    fun refusal(context: Context, apk: File): ApkRefusal? {
        val packageManager = context.packageManager
        val flags = PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
        val archive = packageManager.getPackageArchiveInfo(apk.path, flags) ?: return ApkRefusal.NotAnApk
        if (archive.packageName != context.packageName) return ApkRefusal.OtherApp
        val installed = packageManager.getPackageInfo(context.packageName, flags)
        if (archive.longVersionCode <= installed.longVersionCode) return ApkRefusal.NotNewer
        val signers = signerDigests(archive)
        if (signers.isEmpty() || signers != signerDigests(installed)) return ApkRefusal.OtherKey
        return null
    }

    private fun signerDigests(info: PackageInfo): Set<String> {
        val signing = info.signingInfo ?: return emptySet()
        val certificates = if (signing.hasMultipleSigners()) signing.apkContentsSigners else signing.signingCertificateHistory
        return certificates.orEmpty().map { signature ->
            MessageDigest.getInstance("SHA-256").digest(signature.toByteArray()).joinToString("") { "%02x".format(it) }
        }.toSet()
    }
}
