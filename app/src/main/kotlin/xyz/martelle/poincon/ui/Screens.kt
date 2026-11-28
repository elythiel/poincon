@file:OptIn(ExperimentalMaterial3Api::class)

package xyz.martelle.poincon.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.platform.LocalContext
import xyz.martelle.poincon.update.ApkRefusal
import xyz.martelle.poincon.update.Release
import xyz.martelle.poincon.update.UpdateProblem
import xyz.martelle.poincon.update.UpdateState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.produceState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import kotlinx.coroutines.CancellationException
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import xyz.martelle.poincon.R
import xyz.martelle.poincon.account.AccountInfo
import xyz.martelle.poincon.account.MailAccount
import xyz.martelle.poincon.sync.SyncStatus
import xyz.martelle.poincon.ticket.ExpiredTicket
import xyz.martelle.poincon.ticket.Ticket
import xyz.martelle.poincon.ticket.TicketEntry
import java.time.LocalDate

/**
 * The tickets that still matter. The ticket to show today comes first, on a large card: the one
 * valid today, else the next one, else the latest. Then the upcoming ones; the past ones and the
 * mails whose link expired are one tap away, on their own screen. The app opens here rather than
 * on a ticket, since next month's ticket arrives days before the current one stops being valid.
 */
@Composable
fun HomeScreen(
    entries: List<TicketEntry>,
    status: SyncStatus,
    fetching: Boolean,
    today: LocalDate,
    onFetch: () -> Unit,
    onOpen: (Ticket) -> Unit,
    onSettings: () -> Unit,
    onHistory: () -> Unit,
) {
    val tickets = entries.filterIsInstance<Ticket>()
    val featured = featuredTicket(tickets, today)
    val rest = tickets.filter { it != featured }
    val upcoming = rest.filter { it.isUpcoming(today) }.sortedBy { it.validity?.from }
    val hasHistory = rest.any { !it.isUpcoming(today) } || entries.any { it is ExpiredTicket }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.app_name))
                        Text(
                            statusText(status, fetching, tickets.firstOrNull()?.receivedOn),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (status.problem != null && !fetching) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onFetch, enabled = !fetching) {
                        Icon(painterResource(R.drawable.ic_refresh), stringResource(R.string.action_refresh))
                    }
                    IconButton(onClick = onSettings) {
                        Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.action_settings))
                    }
                },
            )
        },
    ) { padding ->
        PullToRefreshBox(isRefreshing = fetching, onRefresh = onFetch, modifier = Modifier.padding(padding).fillMaxSize()) {
            if (entries.isEmpty()) {
                Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
                    Text(stringResource(if (fetching) R.string.home_empty_syncing else R.string.home_empty), modifier = Modifier.padding(32.dp))
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (featured != null) {
                        item(key = featured.key) { FeaturedCard(featured, today, onClick = { onOpen(featured) }) }
                    }
                    section(R.string.section_upcoming, upcoming) { TicketCard(it, onClick = { onOpen(it) }) }
                    if (hasHistory) {
                        item(key = "history") { HistoryLink(onHistory, Modifier.padding(top = 16.dp)) }
                    }
                }
            }
        }
    }
}

private fun LazyListScope.section(title: Int, tickets: List<Ticket>, card: @Composable (Ticket) -> Unit) {
    if (tickets.isEmpty()) return
    item(key = "header-$title") { SectionHeader(title) }
    items(tickets, key = { it.key }) { card(it) }
}

@Composable
internal fun SectionHeader(title: Int) {
    Text(
        stringResource(title),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 4.dp),
    )
}

private fun featuredTicket(tickets: List<Ticket>, today: LocalDate): Ticket? =
    tickets.firstOrNull { it.validity?.contains(today) == true }
        ?: tickets.filter { it.isUpcoming(today) }.minByOrNull { it.validity!!.from }
        ?: tickets.firstOrNull()

private fun Ticket.isUpcoming(today: LocalDate) = validity?.from?.isAfter(today) == true

@Composable
private fun ticketTitle(ticket: Ticket): String =
    ticket.validity?.let { validityTitle(it) } ?: stringResource(R.string.home_received_on, formatDay(ticket.receivedOn))

/** The ticket to show today: a tonal card, the month large, one tap to the barcode. */
@Composable
private fun FeaturedCard(ticket: Ticket, today: LocalDate, onClick: () -> Unit) {
    val validity = ticket.validity
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(24.dp)) {
            val label = when {
                validity != null && today in validity -> R.string.validity_current
                ticket.isUpcoming(today) -> R.string.validity_upcoming
                else -> R.string.validity_latest
            }
            Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            Text(ticketTitle(ticket), style = MaterialTheme.typography.displaySmall)
            if (validity != null) {
                Text(validityDays(validity), style = MaterialTheme.typography.bodyLarge)
            }
            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.home_received_on, formatDayShort(ticket.receivedOn)),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = onClick) { Text(stringResource(R.string.action_show_ticket)) }
            }
        }
    }
}

@Composable
private fun TicketCard(ticket: Ticket, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(ticketTitle(ticket), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.home_received_on, formatDayShort(ticket.receivedOn)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The way to the past tickets, quiet: they rarely matter at an inspection. */
@Composable
private fun HistoryLink(onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedCard(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_history), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                stringResource(R.string.history_title),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f).padding(horizontal = 16.dp),
            )
            Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The tickets whose month is over, newest first, then the mails whose link expired. */
@Composable
fun HistoryScreen(entries: List<TicketEntry>, today: LocalDate, onOpen: (Ticket) -> Unit, onBack: () -> Unit) {
    val tickets = entries.filterIsInstance<Ticket>()
    val featured = featuredTicket(tickets, today)
    val past = tickets.filter { it != featured && !it.isUpcoming(today) }
    val expired = entries.filterIsInstance<ExpiredTicket>()
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.history_title)) }, navigationIcon = { BackButton(onBack) }) },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            section(R.string.section_past, past) { TicketCard(it, onClick = { onOpen(it) }) }
            if (expired.isNotEmpty()) {
                item(key = "header-expired") { SectionHeader(R.string.section_expired) }
                item(key = "expired") { ExpiredCard(expired) }
            }
        }
    }
}

/** The mails whose link expired, grouped on one quiet card: they say which months are missing. */
@Composable
private fun ExpiredCard(expired: List<ExpiredTicket>) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 8.dp)) {
            expired.forEach { entry ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.home_received_on, formatDay(entry.receivedOn)),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Text(stringResource(R.string.ticket_expired_link), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/**
 * One ticket, barcode first: what the inspector scans, on a white card so it reads in the dark
 * theme too. The whole PDF is one tap away, and shown directly when no barcode is found.
 */
@Composable
fun TicketScreen(ticket: Ticket, onBack: () -> Unit) {
    var showPdf by rememberSaveable(ticket.key) { mutableStateOf(false) }
    val validity = ticket.validity
    KeepScreenBright()
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(ticketTitle(ticket))
                        if (validity != null) {
                            Text(validityDays(validity), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().padding(horizontal = 16.dp)) {
            // The PDF takes all the height; the code alone sits on a square card, centered, as large
            // as the screen allows (the width on the main screen, the height on the cover screen).
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White, contentColor = Color.Black),
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = if (showPdf) Modifier.fillMaxSize() else Modifier.size(min(maxWidth, maxHeight)),
                ) {
                    if (showPdf) {
                        TicketPages(ticket.file, Modifier.fillMaxSize())
                    } else {
                        TicketCode(ticket.file, onMissing = { showPdf = true }, modifier = Modifier.fillMaxSize().padding(8.dp))
                    }
                }
            }
            if (!showPdf) {
                // Printed on the ticket: the inspector also asks for an ID.
                Text(
                    stringResource(R.string.ticket_id_reminder),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                )
            }
            FilledTonalButton(onClick = { showPdf = !showPdf }, modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
                Text(stringResource(if (showPdf) R.string.action_show_code else R.string.action_show_pdf))
            }
        }
    }
}

/** What can be set: the mailbox (opens its own screen) and the accent color, picked in place. */
@Composable
fun SettingsScreen(
    account: AccountInfo,
    accentSeed: Int?,
    updates: UpdatesUi,
    onAccount: () -> Unit,
    onPickAccent: (Int?) -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.settings_title)) }, navigationIcon = { BackButton(onBack) }) },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SectionHeader(R.string.account_title)
            Card(
                onClick = onAccount,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(account.address.orEmpty(), style = MaterialTheme.typography.titleMedium)
                        Text(
                            serverLine(account),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            SectionHeader(R.string.accent_title)
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier.fillMaxWidth(),
            ) {
                AccentPicker(accentSeed, onPickAccent, Modifier.padding(12.dp))
            }
            SectionHeader(R.string.updates_title)
            UpdatesCard(updates)
        }
    }
}

/** What the settings show of the self-update, and what they can ask of it. */
class UpdatesUi(
    val enabled: Boolean,
    val installed: String,
    val state: UpdateState,
    val onCheck: () -> Unit,
    val onInstall: (Release) -> Unit,
)

/**
 * The installed version, the last check's outcome, and the one action that makes sense next.
 * Installing first needs Android's « install unknown apps » permission for Poinçon: without it,
 * the button opens that setting instead.
 */
@Composable
private fun UpdatesCard(updates: UpdatesUi) {
    val context = LocalContext.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.updates_installed, updates.installed), style = MaterialTheme.typography.titleMedium)
            if (!updates.enabled) {
                Text(stringResource(R.string.updates_debug), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                return@Column
            }
            val state = updates.state
            updateStatus(state)?.let { (text, isError) ->
                Text(text, style = MaterialTheme.typography.bodyMedium, color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            // What the new version brings, as written on its GitHub release.
            if (state is UpdateState.Available && state.release.notes.isNotBlank()) {
                Text(
                    state.release.notes,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 14,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }
            when (state) {
                UpdateState.Checking, UpdateState.Downloading, UpdateState.Installing -> LinearProgressIndicator(Modifier.fillMaxWidth())
                is UpdateState.Available -> Button(
                    onClick = {
                        if (context.packageManager.canRequestPackageInstalls()) {
                            updates.onInstall(state.release)
                        } else {
                            context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        stringResource(
                            if (context.packageManager.canRequestPackageInstalls()) R.string.updates_install else R.string.updates_allow_install,
                            state.release.version.toString(),
                        ),
                    )
                }
                else -> OutlinedButton(onClick = updates.onCheck, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.updates_check))
                }
            }
        }
    }
}

/** The status line under the version, and whether it reports a problem. */
@Composable
private fun updateStatus(state: UpdateState): Pair<String, Boolean>? = when (state) {
    UpdateState.Idle -> null
    UpdateState.Checking -> stringResource(R.string.updates_checking) to false
    UpdateState.UpToDate -> stringResource(R.string.updates_up_to_date) to false
    is UpdateState.Available -> stringResource(R.string.updates_available, state.release.version.toString()) to false
    UpdateState.Downloading -> stringResource(R.string.updates_downloading) to false
    UpdateState.Installing -> stringResource(R.string.updates_installing) to false
    is UpdateState.Failed -> when (val problem = state.problem) {
        UpdateProblem.Network -> stringResource(R.string.updates_error_network)
        UpdateProblem.InstallAborted -> stringResource(R.string.updates_error_aborted)
        is UpdateProblem.InstallFailed -> stringResource(R.string.updates_error_install, problem.message.orEmpty())
        is UpdateProblem.Refused -> stringResource(
            when (problem.refusal) {
                ApkRefusal.NotAnApk -> R.string.updates_refused_not_apk
                ApkRefusal.OtherApp -> R.string.updates_refused_other_app
                ApkRefusal.NotNewer -> R.string.updates_refused_not_newer
                ApkRefusal.OtherKey -> R.string.updates_refused_other_key
            },
        )
    } to true
}

/** The form's output: a null [password] keeps the stored one, a null [username] logs in with the address. */
class AccountInput(val address: String, val host: String, val port: Int, val username: String?, val password: String?)

/**
 * The mailbox. With an account saved, a summary first: the form only opens to change it, so
 * looking at the account never feels like being signed out. Forgetting it asks first.
 */
@Composable
fun AccountScreen(
    info: AccountInfo,
    onSave: (AccountInput) -> Unit,
    onForget: () -> Unit,
    onBack: (() -> Unit)?,
    onLoadFolders: suspend () -> List<String> = { emptyList() },
    onPickFolder: (String?) -> Unit = {},
) {
    var editing by rememberSaveable { mutableStateOf(!info.isComplete) }
    var confirmForget by rememberSaveable { mutableStateOf(false) }
    var choosingFolder by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.account_title)) },
                navigationIcon = { if (onBack != null) BackButton(onBack) },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (info.isComplete && !editing) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.account_connected_label), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text(info.address.orEmpty(), style = MaterialTheme.typography.titleLarge)
                        Text(serverLine(info), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(stringResource(R.string.account_connected_detail), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Card(
                    onClick = { choosingFolder = true },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.folder_title), style = MaterialTheme.typography.titleMedium)
                            Text(
                                info.folder ?: stringResource(R.string.folder_all),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(stringResource(R.string.folder_choose), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }
                OutlinedButton(onClick = { editing = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.account_edit))
                }
                TextButton(onClick = { confirmForget = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.account_forget), color = MaterialTheme.colorScheme.error)
                }
            } else {
                AccountForm(info, onSave)
            }
        }
    }

    if (choosingFolder) {
        FolderDialog(
            current = info.folder,
            load = onLoadFolders,
            onPick = { folder -> choosingFolder = false; onPickFolder(folder) },
            onDismiss = { choosingFolder = false },
        )
    }

    if (confirmForget) {
        AlertDialog(
            onDismissRequest = { confirmForget = false },
            title = { Text(stringResource(R.string.account_forget_title)) },
            text = { Text(stringResource(R.string.account_forget_text)) },
            confirmButton = {
                TextButton(onClick = { confirmForget = false; onForget() }) {
                    Text(stringResource(R.string.account_forget_confirm), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmForget = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

private sealed interface FolderList {
    data object Loading : FolderList
    class Loaded(val folders: List<String>) : FolderList
    data object Failed : FolderList
}

/** The mailbox's folders, listed from the server; « all folders » first. Picking one closes the dialog. */
@Composable
private fun FolderDialog(current: String?, load: suspend () -> List<String>, onPick: (String?) -> Unit, onDismiss: () -> Unit) {
    val list by produceState<FolderList>(FolderList.Loading) {
        value = try {
            FolderList.Loaded(load())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FolderList.Failed
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.folder_dialog_title)) },
        text = {
            when (val folders = list) {
                FolderList.Loading -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                FolderList.Failed -> Text(stringResource(R.string.folder_load_failed))
                is FolderList.Loaded -> LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    item { FolderRow(stringResource(R.string.folder_all), selected = current == null) { onPick(null) } }
                    items(folders.folders) { folder -> FolderRow(folder, selected = folder == current) { onPick(folder) } }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun FolderRow(name: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).selectable(selected = selected, role = Role.RadioButton, onClick = onClick).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 8.dp))
    }
}

/** « imap.example.org:993 », with the login when it is not the address. */
@Composable
fun serverLine(info: AccountInfo): String {
    val server = "${info.host.orEmpty()}:${info.port}"
    val login = info.username ?: return server
    return stringResource(R.string.account_server_with_login, server, login)
}

/**
 * The mailbox settings. The password field starts empty and is never put in saved state; left
 * empty while a password is stored, the stored one is kept.
 */
@Composable
private fun AccountForm(info: AccountInfo, onSave: (AccountInput) -> Unit) {
    var address by rememberSaveable { mutableStateOf(info.address.orEmpty()) }
    var host by rememberSaveable { mutableStateOf(info.host.orEmpty()) }
    var port by rememberSaveable { mutableStateOf(info.port.toString()) }
    var username by rememberSaveable { mutableStateOf(info.username.orEmpty()) }
    // Not rememberTextFieldState: that one is saveable, and the password must stay out of saved state.
    val password = remember { TextFieldState() }
    var showErrors by rememberSaveable { mutableStateOf(false) }
    val addressValid = MailAccount.isPlausibleAddress(address)
    val hostValid = MailAccount.isPlausibleHost(host)
    val parsedPort = MailAccount.parsePort(port)
    val newPassword = MailAccount.normalizePassword(password.text.toString())
    val passwordValid = newPassword != null || info.hasPassword

    Text(stringResource(R.string.account_intro), style = MaterialTheme.typography.bodyMedium)
    OutlinedTextField(
        value = address,
        onValueChange = { address = it },
        label = { Text(stringResource(R.string.account_address)) },
        singleLine = true,
        isError = showErrors && !addressValid,
        supportingText = { if (showErrors && !addressValid) Text(stringResource(R.string.account_invalid_address)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrectEnabled = false),
        modifier = Modifier.fillMaxWidth(),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = host,
            onValueChange = { host = it },
            label = { Text(stringResource(R.string.account_host)) },
            placeholder = { Text(stringResource(R.string.account_host_hint)) },
            singleLine = true,
            isError = showErrors && !hostValid,
            supportingText = { if (showErrors && !hostValid) Text(stringResource(R.string.account_invalid_host)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = port,
            onValueChange = { port = it.filter(Char::isDigit).take(5) },
            label = { Text(stringResource(R.string.account_port)) },
            singleLine = true,
            isError = showErrors && parsedPort == null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.width(96.dp),
        )
    }
    OutlinedTextField(
        value = username,
        onValueChange = { username = it },
        label = { Text(stringResource(R.string.account_username)) },
        placeholder = { Text(address.ifBlank { stringResource(R.string.account_address) }) },
        supportingText = { Text(stringResource(R.string.account_username_hint)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrectEnabled = false),
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedSecureTextField(
        state = password,
        label = { Text(stringResource(R.string.account_password)) },
        isError = showErrors && !passwordValid,
        supportingText = {
            when {
                showErrors && !passwordValid -> Text(stringResource(R.string.account_invalid_password))
                info.hasPassword -> Text(stringResource(R.string.account_password_keep))
                else -> Text(stringResource(R.string.account_password_hint))
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
    Button(
        onClick = {
            if (addressValid && hostValid && parsedPort != null && passwordValid) {
                onSave(AccountInput(address.trim(), host.trim(), parsedPort, username.trim().ifEmpty { null }, newPassword))
            } else {
                showErrors = true
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(stringResource(R.string.account_save))
    }
}

@Composable
private fun BackButton(onBack: () -> Unit) {
    IconButton(onClick = onBack) {
        Icon(painterResource(R.drawable.ic_back), stringResource(R.string.action_back))
    }
}
