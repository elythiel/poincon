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
    data object Settings : Screen
    data object Account : Screen
    data class Viewer(val fileName: String) : Screen
}

private val ScreenSaver = Saver<Screen, String>(
    save = { screen ->
        when (screen) {
            Screen.Home -> "home"
            Screen.Settings -> "settings"
            Screen.Account -> "account"
            is Screen.Viewer -> "viewer:${screen.fileName}"
        }
    },
    restore = { saved ->
        when {
            saved == "settings" -> Screen.Settings
            saved == "account" -> Screen.Account
            saved.startsWith("viewer:") -> Screen.Viewer(saved.removePrefix("viewer:"))
            else -> Screen.Home
        }
    },
)

/** Wires the stores to the screens. The account screen comes first until one is saved. */
@Composable
fun PoinconApp() {
    val context = LocalContext.current
    val app = context.poincon
    val scope = rememberCoroutineScope()

    val account by remember {
        app.accounts.info.map { info -> if (info.isComplete) AccountState.Set(info) else AccountState.Incomplete(info) }
    }.collectAsStateWithLifecycle(AccountState.Loading)
    val entries by app.tickets.entries.collectAsStateWithLifecycle()
    val status by app.syncStatus.status.collectAsStateWithLifecycle(SyncStatus.Never)
    val fetching by remember { SyncScheduler.isFetching(context) }.collectAsStateWithLifecycle(false)
    var screen by rememberSaveable(stateSaver = ScreenSaver) { mutableStateOf<Screen>(Screen.Home) }
    val accentSeed by app.accent.seed.collectAsStateWithLifecycle(initialValue = null)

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
            val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
            LaunchedEffect(Unit) {
                if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            BackHandler(enabled = screen != Screen.Home) {
                screen = if (screen == Screen.Account) Screen.Settings else Screen.Home
            }

            when (val shown = screen) {
                Screen.Home -> HomeScreen(
                    entries = entries,
                    today = LocalDate.now(),
                    status = status,
                    fetching = fetching,
                    onFetch = { SyncScheduler.fetchNow(context) },
                    onOpen = { screen = Screen.Viewer(it.file.name) },
                    onSettings = { screen = Screen.Settings },
                )
                Screen.Settings -> SettingsScreen(
                    account = current.info,
                    accentSeed = accentSeed,
                    onAccount = { screen = Screen.Account },
                    onPickAccent = { seed -> scope.launch { app.accent.set(seed) } },
                    onBack = { screen = Screen.Home },
                )
                is Screen.Viewer -> {
                    val ticket = entries.filterIsInstance<Ticket>().firstOrNull { it.file.name == shown.fileName }
                    if (ticket != null) {
                        TicketScreen(ticket, onBack = { screen = Screen.Home })
                    } else {
                        LaunchedEffect(shown) { screen = Screen.Home }
                    }
                }
                Screen.Account -> AccountScreen(
                    info = current.info,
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
