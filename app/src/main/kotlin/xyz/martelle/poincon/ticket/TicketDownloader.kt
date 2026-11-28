package xyz.martelle.poincon.ticket

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import javax.net.ssl.HttpsURLConnection

sealed interface Download {
    class Pdf(val bytes: ByteArray) : Download
    /** The CDN no longer serves the file: an old mail whose link has expired. */
    data object Expired : Download
    data class Failed(val reason: String) : Download
}

class TicketDownloader {

    /** Downloads a link already vetted by [TicketLink]. Never follows a redirect: it could leave [TicketLink.HOST]. */
    suspend fun download(uri: URI): Download = withContext(Dispatchers.IO) {
        val connection = uri.toURL().openConnection() as HttpsURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = TIMEOUT_MILLIS
            connection.readTimeout = TIMEOUT_MILLIS
            when (val code = connection.responseCode) {
                HttpURLConnection.HTTP_OK -> {
                    val bytes = connection.inputStream.use { it.readAtMost(MAX_BYTES) }
                        ?: return@withContext Download.Failed("fichier trop gros")
                    if (Pdf.looksLikePdf(bytes)) Download.Pdf(bytes) else Download.Failed("pas un PDF")
                }
                in EXPIRED_CODES -> Download.Expired
                else -> Download.Failed("HTTP $code")
            }
        } catch (e: IOException) {
            Download.Failed(e.javaClass.simpleName)
        } finally {
            connection.disconnect()
        }
    }

    /** The whole stream, or null when it is longer than [limit]. */
    private fun java.io.InputStream.readAtMost(limit: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        while (true) {
            val read = read(buffer)
            if (read < 0) return out.toByteArray()
            if (out.size() + read > limit) return null
            out.write(buffer, 0, read)
        }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 30_000
        const val MAX_BYTES = 10 * 1024 * 1024
        val EXPIRED_CODES = setOf(401, 403, 404, 410)
    }
}
