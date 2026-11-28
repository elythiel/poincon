package xyz.martelle.poincon.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionTest {

    @Test
    fun `reads tags and version names`() {
        assertEquals(Version(listOf(1, 2, 3)), Version.parse("v1.2.3"))
        assertEquals(Version(listOf(1, 0, 0)), Version.parse("1.0.0-debug"))
        assertNull(Version.parse("latest"))
        assertNull(Version.parse("v1.x"))
    }

    @Test
    fun `compares part by part, numerically`() {
        assertTrue(Version.parse("1.10.0")!! > Version.parse("1.9.9")!!)
        assertTrue(Version.parse("2.0")!! > Version.parse("1.99.99")!!)
        assertEquals(0, Version.parse("1.2")!!.compareTo(Version.parse("1.2.0")!!))
    }
}
