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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Only a fresh start reads the intent: folding the phone recreates the activity with the same one.
        if (savedInstanceState == null) requestedTicket = intent.getStringExtra(EXTRA_TICKET)
        addOnNewIntentListener { requestedTicket = it.getStringExtra(EXTRA_TICKET) }
        setContent {
            val seed by poincon.accent.seed.collectAsStateWithLifecycle(initialValue = null)
            PoinconTheme(seed) {
                PoinconApp(requestedTicket = requestedTicket, onRequestHandled = { requestedTicket = null })
            }
        }
    }

    companion object {
        private const val EXTRA_TICKET = "xyz.martelle.poincon.extra.TICKET"

        /** Opens the app on [ticketFile]'s barcode, or on the list when null. */
        fun intent(context: Context, ticketFile: String?): Intent =
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .apply { if (ticketFile != null) putExtra(EXTRA_TICKET, ticketFile) }
    }
}
