package xyz.martelle.poincon.ui

import androidx.compose.runtime.Composable
import android.content.Context
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import xyz.martelle.poincon.R
import xyz.martelle.poincon.sync.SyncProblem
import xyz.martelle.poincon.sync.SyncStatus
import xyz.martelle.poincon.sync.isOverdue
import xyz.martelle.poincon.ticket.Validity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DAY = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH)
private val SHORT_DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH)
private val MONTH = DateTimeFormatter.ofPattern("LLLL yyyy", Locale.FRENCH)
private val MONTH_NAME = DateTimeFormatter.ofPattern("LLLL", Locale.FRENCH)
private val DAY_IN_MONTH = DateTimeFormatter.ofPattern("d MMMM", Locale.FRENCH)
private val MOMENT = DateTimeFormatter.ofPattern("d MMM 'à' HH:mm", Locale.FRENCH)

fun formatDay(day: LocalDate): String = DAY.format(day)

/** « 25 octobre », the year left out: the list spans a few months at most. */
fun formatDayShort(day: LocalDate): String = DAY_IN_MONTH.format(day)

/** « Du 1er au 30 novembre » for a monthly ticket, else « Du 3 déc. 2026 au 2 janv. 2027 ». */
@Composable
fun validityDays(validity: Validity): String {
    val month = validity.month
        ?: return stringResource(R.string.validity_range, SHORT_DAY.format(validity.from), SHORT_DAY.format(validity.until))
    return stringResource(R.string.validity_range, frenchDay(validity.from.dayOfMonth), frenchDay(validity.until.dayOfMonth) + " " + MONTH_NAME.format(month))
}

/** French writes the first of the month « 1er ». */
private fun frenchDay(day: Int) = if (day == 1) "1er" else day.toString()

/** « Décembre 2026 » for a monthly ticket, else « Du 3 déc. 2026 au 2 janv. 2027 ». */
fun validityTitle(validity: Validity, context: Context): String {
    val month = validity.month ?: return context.getString(R.string.validity_range, SHORT_DAY.format(validity.from), SHORT_DAY.format(validity.until))
    return MONTH.format(month).replaceFirstChar { it.titlecase(Locale.FRENCH) }
}

@Composable
fun validityTitle(validity: Validity): String = validityTitle(validity, LocalContext.current)

private fun formatMoment(instant: Instant): String = MOMENT.format(instant.atZone(ZoneId.systemDefault()))

/** One line under the title: when the last fetch ran, what went wrong if anything, and a warning when the latest ticket is overdue. */
@Composable
fun statusText(status: SyncStatus, fetching: Boolean, latest: LocalDate?): String {
    val parts = mutableListOf<String>()
    val lastRunAt = status.lastRunAt
    parts += when {
        fetching -> stringResource(R.string.status_syncing)
        lastRunAt == null -> stringResource(R.string.status_never)
        status.problem != null -> stringResource(R.string.status_error, formatMoment(lastRunAt), problemText(status.problem))
        else -> stringResource(R.string.status_ok, formatMoment(lastRunAt))
    }
    if (latest != null && isOverdue(latest, LocalDate.now())) parts += stringResource(R.string.status_overdue)
    return parts.joinToString(" · ")
}

@Composable
private fun problemText(problem: SyncProblem): String = when (problem) {
    SyncProblem.Auth -> stringResource(R.string.error_auth)
    SyncProblem.Network -> stringResource(R.string.error_network)
    is SyncProblem.FolderMissing -> stringResource(R.string.error_folder_missing, problem.folder)
    is SyncProblem.Download -> stringResource(R.string.error_download, problem.reason)
    SyncProblem.Unknown -> stringResource(R.string.error_unknown)
}
