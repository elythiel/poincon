package xyz.martelle.poincon.account

/**
 * A mail address and the password the app logs in with
 * (with two-factor authentication on, the account password is refused over IMAP).
 * [toString] never prints the password.
 */
class MailAccount(val address: String, val password: String) {
    override fun toString(): String = "MailAccount($address, password=***)"

    companion object {
        fun isPlausibleAddress(input: String): Boolean {
            val address = input.trim()
            val at = address.indexOf('@')
            return at > 0 && at == address.lastIndexOf('@') && '.' in address.substring(at + 1)
        }

        /** Surrounding spaces come from copy-paste; the password itself is kept verbatim. */
        fun normalizePassword(input: String): String? = input.trim().ifEmpty { null }
    }
}
