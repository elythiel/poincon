package xyz.martelle.poincon.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MailAccountTest {

    @Test
    fun `password keeps inner characters and drops copy-paste spaces`() {
        assertEquals("a b\$c", MailAccount.normalizePassword("  a b\$c \n"))
        assertNull(MailAccount.normalizePassword("   "))
    }

    @Test
    fun `address needs one at sign and a dotted domain`() {
        assertTrue(MailAccount.isPlausibleAddress(" someone@example.org "))
        assertFalse(MailAccount.isPlausibleAddress("someone"))
        assertFalse(MailAccount.isPlausibleAddress("a@b@example.org"))
    }

    @Test
    fun `toString hides the password`() {
        assertFalse("s3cret-pass" in MailAccount("someone@example.org", "s3cret-pass").toString())
    }
}
