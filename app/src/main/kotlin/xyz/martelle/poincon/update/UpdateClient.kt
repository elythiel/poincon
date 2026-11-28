package xyz.martelle.poincon.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/** The public repository's releases, read without authentication (60 requests an hour, plenty for a daily check). */
class UpdateClient(private val repository: String) {

    /** The latest release, or null when none is published or it carries no APK. */
    suspend fun latestRelease(): Release? = withContext(Dispatchers.IO) {
        val connection = open(URL("https://api.github.com/repos/$repository/releases/latest"))
        try {
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            when (val code = connection.responseCode) {
                HttpURLConnection.HTTP_OK -> ReleaseJson.parse(connection.inputStream.use { it.readBytes().decodeToString() })
                HttpURLConnection.HTTP_NOT_FOUND -> null
                else -> throw IOException("HTTP $code")
            }
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Downloads the release's APK into [target]. GitHub redirects to its asset storage, over HTTPS; what
     * the file holds is checked afterwards by [ApkCheck], not trusted from where it came.
     */
    suspend fun download(release: Release, target: File) = withContext(Dispatchers.IO) {
        val connection = open(URL(release.apkUrl))
        try {
            connection.instanceFollowRedirects = true
            if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${connection.responseCode}")
            if (connection.url.protocol != "https") throw IOException("redirected off HTTPS")
            target.parentFile?.mkdirs()
            val partial = File(target.path + ".part")
            connection.inputStream.use { input ->
                partial.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > MAX_BYTES) throw IOException("APK too large")
                        output.write(buffer, 0, read)
                    }
                }
            }
            if (!partial.renameTo(target)) throw IOException("rename failed")
        } finally {
            connection.disconnect()
        }
    }

    private fun open(url: URL): HttpsURLConnection = (url.openConnection() as HttpsURLConnection).apply {
        connectTimeout = TIMEOUT_MILLIS
        readTimeout = TIMEOUT_MILLIS
        setRequestProperty("User-Agent", "Poincon-Updater")
    }

    private companion object {
        const val TIMEOUT_MILLIS = 30_000
        const val MAX_BYTES = 50L * 1024 * 1024
    }
}
