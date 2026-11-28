package xyz.martelle.poincon.sync

import jakarta.mail.AuthenticationFailedException
import jakarta.mail.MessagingException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import xyz.martelle.poincon.account.AccountStore
import xyz.martelle.poincon.mail.FolderMissingException
import xyz.martelle.poincon.mail.TicketMail
import xyz.martelle.poincon.mail.TicketMailbox
import xyz.martelle.poincon.ticket.Download
import xyz.martelle.poincon.ticket.Ticket
import xyz.martelle.poincon.ticket.TicketDownloader
import xyz.martelle.poincon.ticket.TicketLink
import xyz.martelle.poincon.ticket.TicketStore
import java.io.IOException
import java.time.Duration
import java.time.Instant
import java.io.File
import java.time.ZoneId

/** What stopped a fetch, or the first recent mail whose ticket could not be downloaded. */
sealed interface SyncProblem {
    data object Auth : SyncProblem
    data object Network : SyncProblem
    data class FolderMissing(val folder: String) : SyncProblem
    data class Download(val reason: String) : SyncProblem
    data object Unknown : SyncProblem
}

/** [newTickets]: the tickets saved by this fetch, validity read. */
class SyncReport(val newTickets: List<Ticket>, val problem: SyncProblem?)

/** One fetch: new subscription mails → links → PDFs on disk. */
class TicketSync(
    private val accounts: AccountStore,
    private val mailbox: TicketMailbox,
    private val downloader: TicketDownloader,
    private val store: TicketStore,
) {
    // The periodic and the « fetch now » work may overlap: one fetch at a time.
    private val mutex = Mutex()

    /** Null when no account is set up. */
    suspend fun run(): SyncReport? = mutex.withLock {
        val account = accounts.load() ?: return null
        val mails = try {
            mailbox.fetchNew(account, store::isDone)
        } catch (e: AuthenticationFailedException) {
            return SyncReport(emptyList(), SyncProblem.Auth)
        } catch (e: FolderMissingException) {
            return SyncReport(emptyList(), SyncProblem.FolderMissing(account.folder.orEmpty()))
        } catch (e: MessagingException) {
            val problem = if (e.causes().any { it is IOException }) SyncProblem.Network else SyncProblem.Unknown
            return SyncReport(emptyList(), problem)
        } catch (e: IOException) {
            return SyncReport(emptyList(), SyncProblem.Network)
        }

        val saved = mutableListOf<File>()
        var problem: SyncProblem? = null
        for (mail in mails) {
            // The sender also mails discount offers and news: no link, nothing to fetch, ever.
            val link = TicketLink.find(mail.body)
            if (link == null) {
                store.markNoTicket(mail.id)
                continue
            }
            val day = mail.receivedAt.atZone(ZoneId.systemDefault()).toLocalDate()
            when (val download = downloader.download(link)) {
                is Download.Pdf -> {
                    saved += store.save(mail.id, day, download.bytes)
                }
                // A fresh link refused may be a CDN hiccup: retried, and reported. An old one is gone for good.
                Download.Expired -> if (mail.isOld()) {
                    store.markExpired(mail.id, day)
                } else {
                    problem = problem ?: SyncProblem.Download("lien refusé")
                }
                is Download.Failed -> problem = problem ?: SyncProblem.Download(download.reason)
            }
        }
        store.refresh()
        val newTickets = store.entries.value.orEmpty().filterIsInstance<Ticket>().filter { it.file in saved }
        SyncReport(newTickets, problem)
    }

    private fun TicketMail.isOld() = Duration.between(receivedAt, Instant.now()) > EXPIRY_GRACE

    private fun Throwable.causes(): Sequence<Throwable> = generateSequence(cause) { it.cause }

    private companion object {
        /** Links last about three months: one refused after a month has not just hiccuped. */
        val EXPIRY_GRACE: Duration = Duration.ofDays(30)
    }
}
