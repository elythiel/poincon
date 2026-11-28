package xyz.martelle.poincon.ticket

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CodeBoundsTest {

    @Test
    fun `bounds enclose the detector's corner points`() {
        val bounds = CodeBounds.around(listOf(220f to 43f, 77f to 44f, 78f to 184f, 221f to 183f))
        assertEquals(CodeBounds(77f, 43f, 221f, 184f), bounds)
        assertEquals(144f, bounds.side)
        assertEquals(149f, bounds.centerX)
    }

    @Test
    fun `growing widens every edge by a share of the side`() {
        assertEquals(CodeBounds(-10f, -10f, 110f, 110f), CodeBounds(0f, 0f, 100f, 100f).grownBy(0.1f))
    }

    @Test
    fun `the cache line reads back, the « none » marker too`() {
        val bounds = CodeBounds(76.5f, 43.1f, 221f, 183.7f)
        assertEquals(bounds, CodeBounds.decode(CodeBounds.encode(bounds)))
        assertNull(CodeBounds.decode(CodeBounds.encode(null)))
    }
}
