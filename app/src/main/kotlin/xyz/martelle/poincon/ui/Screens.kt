@file:OptIn(ExperimentalMaterial3Api::class)

package xyz.martelle.poincon.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import xyz.martelle.poincon.R
import xyz.martelle.poincon.account.MailAccount
import xyz.martelle.poincon.sync.SyncStatus
import xyz.martelle.poincon.ticket.ExpiredTicket
import xyz.martelle.poincon.ticket.Ticket
import xyz.martelle.poincon.ticket.TicketEntry
import java.time.LocalDate

/**
 * Every mail that held a ticket, newest first: the app opens on this list, not on the latest
 * ticket, since next month's ticket arrives days before the current one stops being valid.
 */
@Composable
fun HomeScreen(
    entries: List<TicketEntry>,
    status: SyncStatus,
    fetching: Boolean,
    today: LocalDate,
    onFetch: () -> Unit,
    onOpen: (Ticket) -> Unit,
    onAccount: () -> Unit,
) {
    val latest = entries.filterIsInstance<Ticket>().firstOrNull()?.receivedOn
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.app_name))
                        Text(statusText(status, fetching, latest), style = MaterialTheme.typography.bodySmall)
                    }
                },
                actions = {
                    IconButton(onClick = onFetch, enabled = !fetching) {
                        Icon(painterResource(R.drawable.ic_refresh), stringResource(R.string.action_refresh))
                    }
                    IconButton(onClick = onAccount) {
                        Icon(painterResource(R.drawable.ic_account), stringResource(R.string.action_account))
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (fetching) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (entries.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(stringResource(if (fetching) R.string.home_empty_syncing else R.string.home_empty))
                }
            } else {
                LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                    items(entries, key = { it.key }) { entry ->
                        when (entry) {
                            is Ticket -> TicketRow(entry, today, onClick = { onOpen(entry) })
                            is ExpiredTicket -> ExpiredRow(entry)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TicketRow(ticket: Ticket, today: LocalDate, onClick: () -> Unit) {
    val validity = ticket.validity
    val received = stringResource(R.string.home_received_on, formatDay(ticket.receivedOn))
    ListItem(
        headlineContent = { Text(if (validity != null) validityTitle(validity) else received) },
        supportingContent = if (validity != null) ({ Text(received) }) else null,
        trailingContent = when {
            validity == null -> null
            today in validity -> ({ Text(stringResource(R.string.validity_current), color = MaterialTheme.colorScheme.primary) })
            today < validity.from -> ({ Text(stringResource(R.string.validity_upcoming)) })
            else -> null
        },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun ExpiredRow(entry: ExpiredTicket) {
    ListItem(
        headlineContent = { Text(stringResource(R.string.home_received_on, formatDay(entry.receivedOn))) },
        supportingContent = { Text(stringResource(R.string.ticket_expired_link)) },
        modifier = Modifier.alpha(0.5f),
    )
}

/**
 * One ticket, barcode first: what the inspector scans. The whole PDF is one tap away, and shown
 * directly when no barcode is found.
 */
@Composable
fun TicketScreen(ticket: Ticket, onBack: () -> Unit) {
    var showPdf by rememberSaveable(ticket.key) { mutableStateOf(false) }
    val validity = ticket.validity
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(if (validity != null) validityTitle(validity) else stringResource(R.string.home_received_on, formatDay(ticket.receivedOn)))
                },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { padding ->
        KeepScreenBright()
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (showPdf) {
                TicketPages(ticket.file, Modifier.weight(1f).fillMaxWidth())
            } else {
                TicketCode(ticket.file, onMissing = { showPdf = true }, modifier = Modifier.weight(1f).fillMaxWidth().padding(16.dp))
            }
            TextButton(onClick = { showPdf = !showPdf }, modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                Text(stringResource(if (showPdf) R.string.action_show_code else R.string.action_show_pdf))
            }
        }
    }
}

/**
 * The mail address and its password. The password field starts empty, even for a saved account,
 * and is never put in saved instance state.
 */
@Composable
fun AccountScreen(
    initialAddress: String,
    onSave: (MailAccount) -> Unit,
    onForget: (() -> Unit)?,
    onBack: (() -> Unit)?,
) {
    var address by rememberSaveable { mutableStateOf(initialAddress) }
    var password by remember { mutableStateOf("") }
    var showErrors by rememberSaveable { mutableStateOf(false) }
    val addressValid = MailAccount.isPlausibleAddress(address)
    val normalizedPassword = MailAccount.normalizePassword(password)
    val uriHandler = LocalUriHandler.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.account_title)) },
                navigationIcon = { if (onBack != null) BackButton(onBack) },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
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
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text(stringResource(R.string.account_password)) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                isError = showErrors && normalizedPassword == null,
                supportingText = { if (showErrors && normalizedPassword == null) Text(stringResource(R.string.account_invalid_password)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                modifier = Modifier.fillMaxWidth(),
            )
            TextButton(onClick = { uriHandler.openUri(PROVIDER_URL) }) {
                Text(stringResource(R.string.account_create_password))
            }
            Button(
                onClick = {
                    if (addressValid && normalizedPassword != null) {
                        onSave(MailAccount(address.trim(), normalizedPassword))
                    } else {
                        showErrors = true
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.account_save))
            }
            if (onForget != null) {
                OutlinedButton(onClick = onForget, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.account_forget))
                }
            }
        }
    }
}

@Composable
private fun BackButton(onBack: () -> Unit) {
    IconButton(onClick = onBack) {
        Icon(painterResource(R.drawable.ic_back), stringResource(R.string.action_back))
    }
}

private const val PROVIDER_URL = "https://example.com"
