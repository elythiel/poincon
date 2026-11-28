package xyz.martelle.poincon.mail

import jakarta.mail.FetchProfile
import jakarta.mail.Folder
import jakarta.mail.Session
import jakarta.mail.UIDFolder
import jakarta.mail.internet.MimeMessage
import jakarta.mail.search.FromStringTerm
import jakarta.mail.search.OrTerm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.eclipse.angus.mail.imap.IMAPFolder
import xyz.martelle.poincon.account.MailAccount
import java.time.Instant
import java.util.Properties

/** A mail from the SNCF subscription service, reduced to what the ticket needs. */
class TicketMail(val id: String, val receivedAt: Instant, val body: String)

/**
 * Reads the subscription mails over IMAP (TLS), read-only: each folder is opened with EXAMINE, so
 * nothing in the mailbox can change (no flag, no move, no deletion), whatever this code does.
 *
 * A server with an « All Mail » folder (RFC 6154 \All, as Gmail has) is searched there only.
 * Otherwise the mails may sit in the inbox, a sorting folder or spam: every folder is searched,
 * except sent mail, drafts and trash. The search runs on the server; only the matching mails are
 * fetched.
 */
class TicketMailbox {

    /** Mails from one of the [SENDERS] whose id [isKnown] rejects, bodies included, each mail once. */
    suspend fun fetchNew(account: MailAccount, isKnown: (String) -> Boolean): List<TicketMail> =
        withContext(Dispatchers.IO) {
            Session.getInstance(sessionProperties()).getStore("imaps").use { store ->
                store.connect(account.host, account.port, account.username, account.password)
                val seen = mutableSetOf<String>()
                val folders = store.defaultFolder.list("*").filterIsInstance<IMAPFolder>()
                (folders.filter { ALL_MAIL in it.attributes }.ifEmpty { folders.filter(::isSearched) })
                    .flatMap { folder -> fetchFrom(folder) { id -> !seen.add(id) || isKnown(id) } }
            }
        }

    private fun isSearched(folder: IMAPFolder): Boolean =
        folder.type and Folder.HOLDS_MESSAGES != 0 && folder.attributes.none { it in SKIPPED_ATTRIBUTES }

    private fun fetchFrom(folder: IMAPFolder, skip: (String) -> Boolean): List<TicketMail> {
        folder.open(Folder.READ_ONLY)
        try {
            val messages = folder.search(OrTerm(SENDERS.map(::FromStringTerm).toTypedArray()))
            if (messages.isEmpty()) return emptyList()
            // Envelopes first (one round trip), bodies only for the mails not stored yet.
            folder.fetch(messages, FetchProfile().apply { add(FetchProfile.Item.ENVELOPE) })
            return messages.filterIsInstance<MimeMessage>().mapNotNull { message ->
                val id = message.messageID ?: "uid:${folder.fullName}:${(folder as UIDFolder).getUID(message)}"
                if (skip(id)) return@mapNotNull null
                val body = bodyText(message) ?: return@mapNotNull null
                // The Date header, set by SNCF: the server's arrival date is the import day for a re-imported mail.
                val date = message.sentDate ?: message.receivedDate ?: return@mapNotNull null
                TicketMail(id, date.toInstant(), body)
            }
        } finally {
            folder.close(false)
        }
    }

    private fun sessionProperties() = Properties().apply {
        // Certificate and host name checked: an intercepted connection fails instead of leaking the password.
        put("mail.imaps.ssl.checkserveridentity", "true")
        put("mail.imaps.connectiontimeout", TIMEOUT_MILLIS)
        put("mail.imaps.timeout", TIMEOUT_MILLIS)
        put("mail.imaps.writetimeout", TIMEOUT_MILLIS)
    }

    companion object {
        /** The current sender, and the one used until mid-2026. */
        val SENDERS = listOf("no-reply@abonnement-regional.sncf", "noreply@abonnement-regional.sncf")
        private const val ALL_MAIL = "\\All"
        private const val TIMEOUT_MILLIS = "30000"

        /** RFC 6154 special-use folders the subscription mails never sit in, and folders with no mail. */
        private val SKIPPED_ATTRIBUTES = setOf("\\Sent", "\\Drafts", "\\Trash", "\\Noselect", "\\NonExistent")
    }
}
