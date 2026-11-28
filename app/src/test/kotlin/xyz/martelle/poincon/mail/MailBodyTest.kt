package xyz.martelle.poincon.mail

import jakarta.mail.Session
import jakarta.mail.internet.MimeMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import xyz.martelle.poincon.ticket.TicketLink
import java.util.Properties

class MailBodyTest {

    private fun parse(raw: String) = MimeMessage(Session.getInstance(Properties()), raw.replace("\n", "\r\n").byteInputStream())

    @Test
    fun `finds the link in a quoted-printable HTML part with soft line breaks`() {
        val message = parse(
            """
            From: no-reply@abonnement-regional.sncf
            Subject: =?UTF-8?Q?Votre_titre_de_transport_mensuel?=
            MIME-Version: 1.0
            Content-Type: multipart/alternative; boundary="b1"

            --b1
            Content-Type: text/plain; charset=UTF-8

            Voir la version HTML.
            --b1
            Content-Type: text/html; charset=UTF-8
            Content-Transfer-Encoding: quoted-printable

            <a href=3D"https://genetix.eto.prod.cdn.vsct.fr/123456789/eto-0f9c2a1e-7b3d-4c=
            55-9e1a-2b8d6c4f0a17" style=3D"color:#ffffff">T=C3=A9l=C3=A9charger mon titre</a>
            --b1--
            """.trimIndent(),
        )
        val body = bodyText(message)!!
        assertEquals(
            "https://genetix.eto.prod.cdn.vsct.fr/123456789/eto-0f9c2a1e-7b3d-4c55-9e1a-2b8d6c4f0a17",
            TicketLink.find(body)?.toString(),
        )
        assert("Télécharger mon titre" in body)
    }

    @Test
    fun `falls back to plain text, and skips text attachments`() {
        val message = parse(
            """
            MIME-Version: 1.0
            Content-Type: multipart/mixed; boundary="b2"

            --b2
            Content-Type: text/html; charset=UTF-8
            Content-Disposition: attachment; filename="cgv.html"

            <p>CGV</p>
            --b2
            Content-Type: text/plain; charset=UTF-8

            Lien : https://genetix.eto.prod.cdn.vsct.fr/1/eto-abc
            --b2--
            """.trimIndent(),
        )
        assertEquals("https://genetix.eto.prod.cdn.vsct.fr/1/eto-abc", TicketLink.find(bodyText(message)!!)?.toString())
    }

    @Test
    fun `returns null for a mail with only a binary attachment`() {
        val message = parse(
            """
            MIME-Version: 1.0
            Content-Type: application/pdf

            JVBERi0=
            """.trimIndent(),
        )
        assertNull(bodyText(message))
    }
}
