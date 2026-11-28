package xyz.martelle.poincon.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import xyz.martelle.poincon.poincon

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val seed by poincon.accent.seed.collectAsStateWithLifecycle(initialValue = null)
            PoinconTheme(seed) {
                PoinconApp()
            }
        }
    }
}
