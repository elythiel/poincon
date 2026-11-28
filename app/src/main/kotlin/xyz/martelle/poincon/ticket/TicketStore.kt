package xyz.martelle.poincon.ticket

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.time.LocalDate

/** What a subscription mail turned into, dated by the day it was sent. */
sealed interface TicketEntry {
    val receivedOn: LocalDate
    val key: String
}

/** A downloaded ticket. [validity] is read from the PDF's text; null when the text is not found. */
data class Ticket(val file: File, override val receivedOn: LocalDate, val validity: Validity?) : TicketEntry {
    override val key: String get() = file.name
}

/** A mail whose link no longer works: listed, so its month is not silently missing. */
data class ExpiredTicket(override val receivedOn: LocalDate, val mailHash: String) : TicketEntry {
    override val key: String get() = "expired-$mailHash"
}

/**
 * Tickets as PDF files in app-private storage, one per mail: `<date>_<mail id hash>.pdf`, with the
 * validity read once into `<name>.validity`. A mail is done when its PDF exists, when its link has
 * long expired (`expired-mails.txt`, kept with its date to be listed), when it holds no ticket
 * link at all: discount offers and other news from the same sender (`no-ticket-mails.txt`), or
 * when its ticket was cleaned up after [Retention] (`purged-mails.txt`): the mail is still in the
 * mailbox, and must not come back at the next fetch.
 */
class TicketStore(context: Context) {

    private val filesDir = context.applicationContext.filesDir
    private val dir = File(filesDir, "tickets").apply { mkdirs() }
    private val expiredFile = File(filesDir, "expired-mails.txt")
    private val noTicketFile = File(filesDir, "no-ticket-mails.txt")
    private val purgedFile = File(filesDir, "purged-mails.txt")

    private val _entries = MutableStateFlow<List<TicketEntry>?>(null)

    /** Newest first; null until the first [refresh] has read the folder. */
    val entries: StateFlow<List<TicketEntry>?> = _entries.asStateFlow()

    /** Cleans up what is past [Retention], then reads the folder again and any validity not read yet. */
    suspend fun refresh(today: LocalDate = LocalDate.now()) {
        _entries.value = withContext(Dispatchers.IO) {
            purge(today)
            scan()
        }
    }

    fun isDone(mailId: String): Boolean {
        val id = TicketFiles.idOf(mailId)
        return dir.list().orEmpty().any { TicketFiles.parse(it)?.second == id } ||
            expiredFile.lines().any { it.substringBefore(' ') == id } ||
            id in noTicketFile.lines() ||
            id in purgedFile.lines()
    }

    fun markNoTicket(mailId: String) {
        noTicketFile.appendText(TicketFiles.idOf(mailId) + "\n")
    }

    fun markExpired(mailId: String, receivedOn: LocalDate) {
        expiredFile.appendText("${TicketFiles.idOf(mailId)} $receivedOn\n")
    }

    /** Written to a temporary file then renamed: a half-written PDF never shows up as a ticket. Listed at the next [refresh]. */
    fun save(mailId: String, receivedOn: LocalDate, bytes: ByteArray): File {
        val target = File(dir, TicketFiles.fileName(mailId, receivedOn))
        val partial = File(dir, "${target.name}.part")
        partial.writeBytes(bytes)
        check(partial.renameTo(target)) { "rename failed" }
        return target
    }

    /** Each mail is marked purged before its files go: an interrupted cleanup never lets it come back. */
    private fun purge(today: LocalDate) {
        dir.listFiles().orEmpty().forEach { pdf ->
            val (day, hash) = TicketFiles.parse(pdf.name) ?: return@forEach
            if (!Retention.isOver(validityOf(pdf)?.until ?: day, today)) return@forEach
            purgedFile.appendText(hash + "\n")
            File(pdf.path + ".validity").delete()
            File(pdf.path + ".code").delete()
            pdf.delete()
        }
        val (old, kept) = expiredFile.lines().partition { line ->
            val day = line.substringAfter(' ', "").let { runCatching { LocalDate.parse(it) }.getOrNull() }
            day != null && Retention.isOver(day, today)
        }
        if (old.isEmpty()) return
        purgedFile.appendText(old.joinToString("") { it.substringBefore(' ') + "\n" })
        expiredFile.writeText(kept.joinToString("") { it + "\n" })
    }

    private fun scan(): List<TicketEntry> {
        val tickets = dir.listFiles().orEmpty().mapNotNull { file ->
            val (day, _) = TicketFiles.parse(file.name) ?: return@mapNotNull null
            Ticket(file, day, validityOf(file))
        }
        val expired = expiredFile.lines().mapNotNull { line ->
            val (hash, day) = line.split(' ').takeIf { it.size == 2 } ?: return@mapNotNull null
            runCatching { ExpiredTicket(LocalDate.parse(day), hash) }.getOrNull()
        }
        return (tickets + expired).sortedWith(compareByDescending<TicketEntry> { it.receivedOn }.thenByDescending { it.key })
    }

    /** Cached beside the PDF: « from until », or « - » when the PDF has no validity line. */
    private fun validityOf(pdf: File): Validity? {
        val cache = File(pdf.path + ".validity")
        if (cache.exists()) return Validity.decode(cache.readText())
        val validity = TicketPdf.readValidity(pdf)
        cache.writeText(Validity.encode(validity))
        return validity
    }

    private fun File.lines(): List<String> = if (exists()) readLines().filter { it.isNotBlank() } else emptyList()
}

/** Tickets are kept 12 months after their last valid day, then cleaned up. */
object Retention {
    const val MONTHS = 12L

    /** [lastDay]: the validity's end, or the reception day when the PDF had no validity line. */
    fun isOver(lastDay: LocalDate, today: LocalDate): Boolean = lastDay < today.minusMonths(MONTHS)
}

internal object TicketFiles {
    private val NAME = Regex("""(\d{4}-\d{2}-\d{2})_([0-9a-f]{16})\.pdf""")

    fun idOf(mailId: String): String = MessageDigest.getInstance("SHA-256")
        .digest(mailId.encodeToByteArray())
        .take(8)
        .joinToString("") { "%02x".format(it) }

    fun fileName(mailId: String, receivedOn: LocalDate) = "${receivedOn}_${idOf(mailId)}.pdf"

    fun parse(name: String): Pair<LocalDate, String>? {
        val match = NAME.matchEntire(name) ?: return null
        val date = runCatching { LocalDate.parse(match.groupValues[1]) }.getOrNull() ?: return null
        return date to match.groupValues[2]
    }
}
