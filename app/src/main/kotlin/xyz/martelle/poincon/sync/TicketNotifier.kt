package xyz.martelle.poincon.sync

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import xyz.martelle.poincon.R
import xyz.martelle.poincon.ui.MainActivity
import xyz.martelle.poincon.ticket.Ticket
import xyz.martelle.poincon.update.Version
import xyz.martelle.poincon.ui.formatDay
import xyz.martelle.poincon.ui.formatDayShort
import xyz.martelle.poincon.ui.validityTitle
import java.time.LocalDate

object TicketNotifier {

    private const val CHANNEL = "new-ticket"
    private const val NEW_TICKET_ID = 1
    private const val OVERDUE_ID = 2
    private const val UPDATE_ID = 3

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL, context.getString(R.string.notif_channel), NotificationManager.IMPORTANCE_DEFAULT)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** « Décembre 2026 disponible »: the month it is for, read from the PDF, rather than the day it came. */
    fun notifyNew(context: Context, ticket: Ticket) = post(
        context,
        NEW_TICKET_ID,
        ticket.file.name,
        ticket.validity?.let { context.getString(R.string.notif_new_ticket_for, validityTitle(it, context)) } ?: context.getString(R.string.notif_new_ticket),
        context.getString(R.string.notif_new_ticket_text, formatDayShort(ticket.receivedOn)),
    )

    fun notifyOverdue(context: Context, latest: LocalDate) = post(
        context,
        OVERDUE_ID,
        null,
        context.getString(R.string.notif_overdue),
        context.getString(R.string.notif_overdue_text, formatDay(latest)),
    )

    /** Tapped, opens the settings, where the update installs. */
    fun notifyUpdate(context: Context, version: Version) = post(
        context,
        UPDATE_ID,
        null,
        context.getString(R.string.notif_update, version.toString()),
        context.getString(R.string.notif_update_text),
        openSettings = true,
    )

    /** Tapped, opens [ticketFile]'s barcode, or the list. Silently skipped when notifications are refused: the home screen says the same. */
    private fun post(context: Context, id: Int, ticketFile: String?, title: String, text: String, openSettings: Boolean = false) {
        if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val open = PendingIntent.getActivity(
            context,
            id,
            MainActivity.intent(context, ticketFile, openSettings),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        context.getSystemService(NotificationManager::class.java).notify(id, notification)
    }
}
