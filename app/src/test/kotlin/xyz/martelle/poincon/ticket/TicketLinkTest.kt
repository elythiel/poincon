package xyz.martelle.poincon.ticket

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TicketLinkTest {

    private val link = "https://genetix.eto.prod.cdn.vsct.fr/123456789/eto-0f9c2a1e-7b3d-4c55-9e1a-2b8d6c4f0a17"

    @Test
    fun `finds the download button's link among the mail's other links`() {
        val html = """
            <a href="https://www.sncf-connect.com/app/account">Mon espace</a>
            <a href="$link"
                style="background:#007e88;color:#ffffff;display:block"
                target="_blank">
                Télécharger mon titre
            </a>
        """.trimIndent()
        assertEquals(link, TicketLink.find(html)?.toString())
    }

    @Test
    fun `decodes ampersands escaped in the href`() {
        assertEquals("$link?a=1&b=2", TicketLink.find("""<a href="$link?a=1&amp;b=2">x</a>""")?.toString())
    }

    @Test
    fun `finds a bare link in a plain text body`() {
        assertEquals(link, TicketLink.find("Votre titre : $link\nBon voyage")?.toString())
    }

    @Test
    fun `rejects lookalike hosts`() {
        assertNull(TicketLink.find("""<a href="https://genetix.eto.prod.cdn.vsct.fr.evil.example/x.pdf">"""))
        assertNull(TicketLink.find("""<a href="https://genetix.eto.prod.cdn.vsct.fr@evil.example/x.pdf">"""))
        assertNull(TicketLink.find("""<a href="https://evil.example/genetix.eto.prod.cdn.vsct.fr/x.pdf">"""))
    }

    @Test
    fun `rejects plain http and explicit ports`() {
        assertNull(TicketLink.find("""<a href="http://genetix.eto.prod.cdn.vsct.fr/eto-1">"""))
        assertNull(TicketLink.find("""<a href="https://genetix.eto.prod.cdn.vsct.fr:8443/eto-1">"""))
    }

    @Test
    fun `returns null when the mail has no ticket link`() {
        assertNull(TicketLink.find("""<a href="https://www.sncf-connect.com/">Mon espace</a>"""))
    }
}
