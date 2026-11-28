package xyz.martelle.poincon

import android.app.Application
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import xyz.martelle.poincon.account.AccountStore
import xyz.martelle.poincon.mail.TicketMailbox
import xyz.martelle.poincon.settings.AccentStore
import xyz.martelle.poincon.sync.SyncScheduler
import xyz.martelle.poincon.sync.SyncStatusStore
import xyz.martelle.poincon.sync.TicketNotifier
import xyz.martelle.poincon.sync.TicketSync
import xyz.martelle.poincon.ticket.TicketDownloader
import xyz.martelle.poincon.ticket.TicketStore
import xyz.martelle.poincon.update.UpdateManager
import xyz.martelle.poincon.update.UpdateWorker

class PoinconApplication : Application() {

    val accounts: AccountStore by lazy { AccountStore(this) }
    val tickets: TicketStore by lazy { TicketStore(this) }
    val syncStatus: SyncStatusStore by lazy { SyncStatusStore(this) }
    val accent: AccentStore by lazy { AccentStore(this) }
    val updates: UpdateManager by lazy { UpdateManager(this, appScope) }
    val mailbox: TicketMailbox by lazy { TicketMailbox() }
    val ticketSync: TicketSync by lazy { TicketSync(accounts, mailbox, TicketDownloader(), tickets) }

    /** Work that must outlive any screen. Lives as long as the process. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        appScope.launch { tickets.refresh() }
        TicketNotifier.createChannel(this)
        SyncScheduler.schedulePeriodic(this)
        UpdateWorker.schedule(this)
    }
}

val Context.poincon: PoinconApplication
    get() = applicationContext as PoinconApplication
