package xyz.martelle.poincon.ticket

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class TicketFilesTest {

    @Test
    fun `a file name reads back as its date and mail id hash`() {
        val day = LocalDate.of(2026, 11, 26)
        val name = TicketFiles.fileName("<abc@sncf>", day)
        assertEquals(day to TicketFiles.idOf("<abc@sncf>"), TicketFiles.parse(name))
    }

    @Test
    fun `different mails get different names`() {
        assertNotEquals(TicketFiles.idOf("<a@sncf>"), TicketFiles.idOf("<b@sncf>"))
    }

    @Test
    fun `ignores partial downloads and foreign files`() {
        val name = TicketFiles.fileName("<abc@sncf>", LocalDate.of(2026, 11, 26))
        assertNull(TicketFiles.parse("$name.part"))
        assertNull(TicketFiles.parse("notes.txt"))
    }
}
