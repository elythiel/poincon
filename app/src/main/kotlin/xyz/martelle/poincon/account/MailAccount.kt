package xyz.martelle.poincon.account

/**
 * An IMAP mailbox: the address the SNCF mails reach, the server, and the password (preferably one
 * dedicated to this app, an app or device password, when the provider offers it). The login is
 * the address unless the provider wants another one. [folder]: the only folder searched (its IMAP
 * full name), or null to search them all. [toString] never prints the password.
 */
class MailAccount(
    val address: String,
    val host: String,
    val port: Int,
    val username: String,
    val password: String,
    val folder: String? = null,
) {
    override fun toString(): String = "MailAccount($address, $username@$host:$port, password=***)"

    companion object {
        const val DEFAULT_PORT = 993

        fun isPlausibleAddress(input: String): Boolean {
            val address = input.trim()
            val at = address.indexOf('@')
            return at > 0 && at == address.lastIndexOf('@') && '.' in address.substring(at + 1)
        }

        fun isPlausibleHost(input: String): Boolean {
            val host = input.trim()
            return host.isNotEmpty() && host.none(Char::isWhitespace) && "://" !in host
        }

        fun parsePort(input: String): Int? = input.trim().toIntOrNull()?.takeIf { it in 1..65535 }

        /** Surrounding spaces come from copy-paste; the password itself is kept verbatim. */
        fun normalizePassword(input: String): String? = input.trim().ifEmpty { null }
    }
}
