package xyz.martelle.poincon.ticket

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RetentionTest {

    private val today = LocalDate.of(2026, 11, 28)

    @Test
    fun `a ticket is kept for 12 months after its last valid day`() {
        assertFalse(Retention.isOver(LocalDate.of(2025, 11, 30), today))
        assertFalse(Retention.isOver(LocalDate.of(2025, 11, 28), today))
    }

    @Test
    fun `then it is cleaned up`() {
        assertTrue(Retention.isOver(LocalDate.of(2025, 11, 27), today))
        assertTrue(Retention.isOver(LocalDate.of(2025, 10, 31), today))
    }
}
