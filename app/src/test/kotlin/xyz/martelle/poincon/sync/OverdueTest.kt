package xyz.martelle.poincon.sync

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class OverdueTest {

    private val latest = LocalDate.of(2026, 11, 25)

    @Test
    fun `a ticket is not overdue until 35 days have passed`() {
        assertFalse(isOverdue(latest, LocalDate.of(2026, 12, 25)))
        assertFalse(isOverdue(latest, LocalDate.of(2026, 12, 30)))
    }

    @Test
    fun `the day after, it is`() {
        assertTrue(isOverdue(latest, LocalDate.of(2026, 12, 31)))
    }
}
