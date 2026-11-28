package xyz.martelle.poincon.ticket

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfTest {

    @Test
    fun `accepts a PDF header at the start or after a few junk bytes`() {
        assertTrue(Pdf.looksLikePdf("%PDF-1.7\n...".encodeToByteArray()))
        assertTrue(Pdf.looksLikePdf("\r\n%PDF-1.4".encodeToByteArray()))
    }

    @Test
    fun `rejects an HTML page, an empty body and a header beyond the first kilobyte`() {
        assertFalse(Pdf.looksLikePdf("<!doctype html><title>Connexion</title>".encodeToByteArray()))
        assertFalse(Pdf.looksLikePdf(ByteArray(0)))
        assertFalse(Pdf.looksLikePdf(ByteArray(2000) + "%PDF-1.7".encodeToByteArray()))
    }
}
