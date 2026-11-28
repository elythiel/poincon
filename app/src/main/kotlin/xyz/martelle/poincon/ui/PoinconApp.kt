package xyz.martelle.poincon.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import xyz.martelle.poincon.account.AccountInfo
import xyz.martelle.poincon.poincon
import xyz.martelle.poincon.sync.SyncScheduler
import xyz.martelle.poincon.sync.SyncStatus
import xyz.martelle.poincon.ticket.Ticket
import java.time.LocalDate

private sealed interface AccountState {
    data object Loading : AccountState
    /** No account, or one saved before the server became a setting: the form, prefilled. */
    data class Incomplete(val info: AccountInfo) : AccountState
    data class Set(val info: AccountInfo) : AccountState
}

private sealed interface Screen {
    data object Home : Screen
    data object History : Screen
    data object Settings : Screen
    data object Account : Screen
    /** [fromHistory]: back returns to the history rather than home. */
    data class Viewer(val fileName: String, val fromHistory: Boolean) : Screen
}

private val ScreenSaver = Saver<Screen, String>(
    save = { screen ->
        when (screen) {
            Screen.Home -> "home"
            Screen.History -> "history"
            Screen.Settings -> "settings"
            Screen.Account -> "account"
            is Screen.Viewer -> (if (screen.fromHistory) "history-viewer:" else "viewer:") + screen.fileName
        }
    },
    restore = { saved ->
        when {
            saved == "history" -> Screen.History
            saved == "settings" -> Screen.Settings
            saved == "account" -> Screen.Account
            saved.startsWith("viewer:") -> Screen.Viewer(saved.removePrefix("viewer:"), fromHistory = false)
            saved.startsWith("history-viewer:") -> Screen.Viewer(saved.removePrefix("history-viewer:"), fromHistory = true)
            else -> Screen.Home
        }
    },
)

/** Where back leads from [screen]. */
private fun parentOf(screen: Screen): Screen = when (screen) {
    Screen.Home, Screen.History, Screen.Settings -> Screen.Home
    Screen.Account -> Screen.Settings
    is Screen.Viewer -> if (screen.fromHistory) Screen.History else Screen.Home
}

/**
 * Wires the stores to the screens. The account screen comes first until one is saved.
 * [requestedTicket]: a ticket a notification asked to open, by file name; [onRequestHandled] once done.
 */
@Composable
fun PoinconApp(requestedTicket: String? = null, requestedSettings: Boolean = false, onRequestHandled: () -> Unit = {}) {
    val context = LocalContext.current
    val app = context.poincon
    val scope = rememberCoroutineScope()

    val account by remember {
        app.accounts.info.map { info -> if (info.isComplete) AccountState.Set(info) else AccountState.Incomplete(info) }
    }.collectAsStateWithLifecycle(AccountState.Loading)
    val loadedEntries by app.tickets.entries.collectAsStateWithLifecycle()
    val entries = loadedEntries.orEmpty()
    val status by app.syncStatus.status.collectAsStateWithLifecycle(SyncStatus.Never)
    val fetching by remember { SyncScheduler.isFetching(context) }.collectAsStateWithLifecycle(false)
    var screen by rememberSaveable(stateSaver = ScreenSaver) { mutableStateOf<Screen>(Screen.Home) }
    // Once per launch: straight to the barcode of the ticket valid today, the one an inspector asks for.
    var launchHandled by rememberSaveable { mutableStateOf(false) }
    val accentSeed by app.accent.seed.collectAsStateWithLifecycle(initialValue = null)
    val updateState by app.updates.state.collectAsStateWithLifecycle()

    val save: (AccountInput) -> Unit = { input ->
        scope.launch {
            app.accounts.save(input.address, input.host, input.port, input.username, input.password)
            SyncScheduler.fetchNow(context)
            screen = Screen.Home
        }
    }

    when (val current = account) {
        AccountState.Loading -> Box(Modifier.fillMaxSize())
        is AccountState.Incomplete -> AccountScreen(info = current.info, onSave = save, onForget = {}, onBack = null)
        is AccountState.Set -> {
            LaunchedEffect(loadedEntries, requestedTicket, requestedSettings) {
                val loaded = loadedEntries ?: return@LaunchedEffect
                if (requestedSettings) {
                    screen = Screen.Settings
                    launchHandled = true
                    onRequestHandled()
                    return@LaunchedEffect
                }
                // A notification's ticket wins over today's, at launch or with the app already open.
                if (requestedTicket != null) {
                    if (loaded.any { it is Ticket && it.file.name == requestedTicket }) screen = Screen.Viewer(requestedTicket, fromHistory = false)
                    launchHandled = true
                    onRequestHandled()
                    return@LaunchedEffect
                }
                if (launchHandled) return@LaunchedEffect
                launchHandled = true
                val today = LocalDate.now()
                val current = loaded.filterIsInstance<Ticket>().firstOrNull { it.validity?.contains(today) == true }
                if (current != null && screen == Screen.Home) screen = Screen.Viewer(current.file.name, fromHistory = false)
            }
            val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
            LaunchedEffect(Unit) {
                if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            BackHandler(enabled = screen != Screen.Home) {
                screen = parentOf(screen)
            }

            when (val shown = screen) {
                Screen.Home -> HomeScreen(
                    entries = entries,
                    today = LocalDate.now(),
                    status = status,
                    fetching = fetching,
                    onFetch = { SyncScheduler.fetchNow(context) },
                    onOpen = { screen = Screen.Viewer(it.file.name, fromHistory = false) },
                    onSettings = { screen = Screen.Settings },
                    onHistory = { screen = Screen.History },
                )
                Screen.History -> HistoryScreen(
                    entries = entries,
                    today = LocalDate.now(),
                    onOpen = { screen = Screen.Viewer(it.file.name, fromHistory = true) },
                    onBack = { screen = Screen.Home },
                )
                Screen.Settings -> SettingsScreen(
                    account = current.info,
                    accentSeed = accentSeed,
                    updates = UpdatesUi(
                        enabled = app.updates.enabled,
                        installed = app.updates.installedVersion?.toString().orEmpty(),
                        state = updateState,
                        onCheck = { scope.launch { app.updates.check() } },
                        onInstall = app.updates::install,
                    ),
                    onAccount = { screen = Screen.Account },
                    onPickAccent = { seed -> scope.launch { app.accent.set(seed) } },
                    onBack = { screen = Screen.Home },
                )
                is Screen.Viewer -> {
                    val ticket = entries.filterIsInstance<Ticket>().firstOrNull { it.file.name == shown.fileName }
                    if (ticket != null) {
                        TicketScreen(ticket, onBack = { screen = parentOf(shown) })
                    } else {
                        LaunchedEffect(shown) { screen = parentOf(shown) }
                    }
                }
                Screen.Account -> AccountScreen(
                    info = current.info,
                    onLoadFolders = { app.mailbox.listFolders(checkNotNull(app.accounts.load())) },
                    onPickFolder = { folder ->
                        scope.launch {
                            app.accounts.setFolder(folder)
                            SyncScheduler.fetchNow(context)
                        }
                    },
                    onSave = save,
                    onForget = {
                        scope.launch {
                            app.accounts.forget()
                            app.syncStatus.clear()
                            screen = Screen.Home
                        }
                    },
                    onBack = { screen = Screen.Settings },
                )
            }
        }
    }
}
