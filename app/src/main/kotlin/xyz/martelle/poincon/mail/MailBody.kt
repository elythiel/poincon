package xyz.martelle.poincon.mail

import jakarta.mail.Part
import jakarta.mail.internet.ContentType
import jakarta.mail.internet.MimeMultipart
import java.nio.charset.Charset

/**
 * The mail's HTML body, else its plain text one, decoded (quoted-printable, base64, charset).
 * Walks the parts by hand rather than through `Part.getContent`, whose content handlers come from
 * Jakarta Activation's registry: one less moving piece on Android.
 */
internal fun bodyText(part: Part): String? = findText(part, "text/html") ?: findText(part, "text/plain")

private fun findText(part: Part, mimeType: String): String? = when {
    part.isMimeType(mimeType) && !Part.ATTACHMENT.equals(part.disposition, ignoreCase = true) -> {
        val charset = ContentType(part.contentType).getParameter("charset")
            ?.let { runCatching { Charset.forName(it) }.getOrNull() }
            ?: Charsets.UTF_8
        part.inputStream.use { it.readBytes().toString(charset) }
    }
    part.isMimeType("multipart/*") -> {
        val multipart = MimeMultipart(part.dataHandler.dataSource)
        (0 until multipart.count).firstNotNullOfOrNull { findText(multipart.getBodyPart(it), mimeType) }
    }
    else -> null
}
