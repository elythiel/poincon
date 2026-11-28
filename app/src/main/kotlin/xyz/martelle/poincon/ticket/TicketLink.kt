package xyz.martelle.poincon.ticket

import java.net.URI

/**
 * Finds the ticket's download link in a mail body. Only HTTPS links to [HOST] qualify: a forged
 * mail can make the app fetch nothing but a file from SNCF's own ticket CDN.
 */
object TicketLink {

    /** VSCT's CDN (SNCF Connect's technical arm), seen in the « Télécharger mon titre » button. */
    const val HOST = "genetix.eto.prod.cdn.vsct.fr"

    // The host must be followed by « / »: rules out « host.evil.com » and « host@evil.com ».
    private val CANDIDATE = Regex("""https://${Regex.escape(HOST)}/[^\s"'<>]+""")

    fun find(body: String): URI? = CANDIDATE.findAll(body)
        .map { it.value.replace("&amp;", "&") }
        .mapNotNull { runCatching { URI(it) }.getOrNull() }
        .firstOrNull { it.scheme == "https" && it.host == HOST && it.userInfo == null && it.port == -1 }
}
