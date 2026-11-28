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
    fun `host is a bare name, not a URL`() {
        assertTrue(MailAccount.isPlausibleHost(" imap.example.org "))
        assertFalse(MailAccount.isPlausibleHost(""))
        assertFalse(MailAccount.isPlausibleHost("imaps://imap.example.org"))
        assertFalse(MailAccount.isPlausibleHost("imap example.org"))
    }

    @Test
    fun `port is between 1 and 65535`() {
        assertEquals(993, MailAccount.parsePort(" 993 "))
        assertNull(MailAccount.parsePort("0"))
        assertNull(MailAccount.parsePort("70000"))
        assertNull(MailAccount.parsePort(""))
    }

    @Test
    fun `toString hides the password`() {
        val account = MailAccount("someone@example.org", "imap.example.org", 993, "someone@example.org", "s3cret-pass")
        assertFalse("s3cret-pass" in account.toString())
    }
}
