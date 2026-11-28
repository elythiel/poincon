package xyz.martelle.poincon.sync

import java.time.LocalDate

/**
 * SNCF mails the ticket on the 25th: past 35 days without a new one, a mail went missing or its
 * format changed and the link is no longer found (the mail would then be ignored as news).
 */
fun isOverdue(latest: LocalDate, today: LocalDate): Boolean = latest.plusDays(OVERDUE_DAYS) < today

private const val OVERDUE_DAYS = 35L
