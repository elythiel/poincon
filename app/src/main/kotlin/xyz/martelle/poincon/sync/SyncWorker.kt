package xyz.martelle.poincon.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import xyz.martelle.poincon.PoinconApplication
import xyz.martelle.poincon.poincon
import xyz.martelle.poincon.ticket.Ticket
import java.time.Instant
import java.time.LocalDate

class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext.poincon
        val report = try {
            app.ticketSync.run() ?: return Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Never logged: the exception could carry mailbox details.
            app.syncStatus.record(Instant.now(), SyncProblem.Unknown)
            return Result.failure()
        }
        app.syncStatus.record(Instant.now(), report.problem)
        report.newTickets.maxByOrNull { it.receivedOn }?.let { TicketNotifier.notifyNew(applicationContext, it) }
        noticeOverdue(app)
        return Result.success()
    }

    /** Once per latest ticket: the notice waits for the next ticket before it can come back. */
    private suspend fun noticeOverdue(app: PoinconApplication) {
        val latest = app.tickets.entries.value.orEmpty().filterIsInstance<Ticket>().firstOrNull()?.receivedOn ?: return
        if (!isOverdue(latest, LocalDate.now())) return
        if (app.syncStatus.staleNoticeFor.first() == latest) return
        TicketNotifier.notifyOverdue(applicationContext, latest)
        app.syncStatus.markStaleNoticeSent(latest)
    }
}
