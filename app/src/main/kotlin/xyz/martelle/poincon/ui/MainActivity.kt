package xyz.martelle.poincon.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import xyz.martelle.poincon.poincon

class MainActivity : ComponentActivity() {

    /** A ticket to open, from a notification: its file name, until the app has opened it. */
    private var requestedTicket by mutableStateOf<String?>(null)

    /** The update notice asks for the settings, where the update installs. */
    private var requestedSettings by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Only a fresh start reads the intent: folding the phone recreates the activity with the same one.
        if (savedInstanceState == null) readRequest(intent)
        addOnNewIntentListener(::readRequest)
        setContent {
            val seed by poincon.accent.seed.collectAsStateWithLifecycle(initialValue = null)
            PoinconTheme(seed) {
                PoinconApp(
                    requestedTicket = requestedTicket,
                    requestedSettings = requestedSettings,
                    onRequestHandled = {
                        requestedTicket = null
                        requestedSettings = false
                    },
                )
            }
        }
    }

    private fun readRequest(intent: Intent) {
        requestedTicket = intent.getStringExtra(EXTRA_TICKET)
        requestedSettings = intent.getBooleanExtra(EXTRA_SETTINGS, false)
    }

    companion object {
        private const val EXTRA_TICKET = "xyz.martelle.poincon.extra.TICKET"
        private const val EXTRA_SETTINGS = "xyz.martelle.poincon.extra.SETTINGS"

        /** Opens the app on [ticketFile]'s barcode, on the settings, or on the list. */
        fun intent(context: Context, ticketFile: String?, openSettings: Boolean = false): Intent =
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .apply {
                    if (ticketFile != null) putExtra(EXTRA_TICKET, ticketFile)
                    if (openSettings) putExtra(EXTRA_SETTINGS, true)
                }
    }
}
