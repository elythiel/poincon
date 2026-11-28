package xyz.martelle.poincon.ticket

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class ValidityTest {

    private val december = Validity(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31))

    @Test
    fun `reads the validity line among the PDF's other text`() {
        val text = "Abonnement\n01/01/1990 REF : ABC123\nUtilisable du 01/12/2026 au 31/12/2026\nAcheté le 25/11/2026 à 08h19"
        assertEquals(december, Validity.parse(text))
    }

    @Test
    fun `no validity line, or an impossible one, gives null`() {
        assertNull(Validity.parse("Acheté le 25/11/2026 à 08h19"))
        assertNull(Validity.parse("Utilisable du 31/12/2026 au 01/12/2026"))
        assertNull(Validity.parse("Utilisable du 32/12/2026 au 31/12/2026"))
    }

    @Test
    fun `a whole calendar month is named, any other range is not`() {
        assertEquals(YearMonth.of(2026, 12), december.month)
        assertNull(Validity(LocalDate.of(2026, 12, 3), LocalDate.of(2027, 1, 2)).month)
        assertEquals(YearMonth.of(2027, 2), Validity(LocalDate.of(2027, 2, 1), LocalDate.of(2027, 2, 28)).month)
    }

    @Test
    fun `both ends are valid days`() {
        assertTrue(LocalDate.of(2026, 12, 1) in december)
        assertTrue(LocalDate.of(2026, 12, 31) in december)
        assertFalse(LocalDate.of(2027, 1, 1) in december)
    }

    @Test
    fun `the cache line reads back, the « none » marker too`() {
        assertEquals(december, Validity.decode(Validity.encode(december)))
        assertNull(Validity.decode(Validity.encode(null)))
    }
}
