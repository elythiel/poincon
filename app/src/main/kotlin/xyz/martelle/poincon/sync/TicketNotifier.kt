package xyz.martelle.poincon.sync

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import xyz.martelle.poincon.R
import xyz.martelle.poincon.ui.MainActivity
import xyz.martelle.poincon.ticket.Ticket
import xyz.martelle.poincon.ui.formatDay
import xyz.martelle.poincon.ui.formatDayShort
import xyz.martelle.poincon.ui.validityTitle
import java.time.LocalDate

object TicketNotifier {

    private const val CHANNEL = "new-ticket"
    private const val NEW_TICKET_ID = 1
    private const val OVERDUE_ID = 2

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL, context.getString(R.string.notif_channel), NotificationManager.IMPORTANCE_DEFAULT)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** « Décembre 2026 disponible »: the month it is for, read from the PDF, rather than the day it came. */
    fun notifyNew(context: Context, ticket: Ticket) = post(
        context,
        NEW_TICKET_ID,
        ticket.validity?.let { context.getString(R.string.notif_new_ticket_for, validityTitle(it, context)) } ?: context.getString(R.string.notif_new_ticket),
        context.getString(R.string.notif_new_ticket_text, formatDayShort(ticket.receivedOn)),
    )

    fun notifyOverdue(context: Context, latest: LocalDate) = post(
        context,
        OVERDUE_ID,
        context.getString(R.string.notif_overdue),
        context.getString(R.string.notif_overdue_text, formatDay(latest)),
    )

    /** Silently skipped when notifications are refused: the home screen says the same. */
    private fun post(context: Context, id: Int, title: String, text: String) {
        if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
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
