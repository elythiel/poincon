package xyz.martelle.poincon.ui

import android.graphics.Bitmap
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import xyz.martelle.poincon.R
import xyz.martelle.poincon.ticket.TicketPdf
import java.io.File
import java.io.IOException

private sealed interface Rendering<out T> {
    data object Loading : Rendering<Nothing>
    class Done<T>(val value: T) : Rendering<T>
    data object Failed : Rendering<Nothing>
}

/** Renders off the main thread, keyed by the file and the width in pixels. */
@Composable
private fun <T> rememberRendering(file: File, widthPx: Int, render: (File, Int) -> T): Rendering<T> {
    val rendering by produceState<Rendering<T>>(Rendering.Loading, file, widthPx) {
        value = withContext(Dispatchers.IO) {
            try {
                Rendering.Done(render(file, widthPx))
            } catch (e: IOException) {
                Rendering.Failed
            } catch (e: SecurityException) {
                Rendering.Failed
            }
        }
    }
    return rendering
}

/** The PDF drawn in-app, page under page at the screen's width: no viewer app, works offline. */
@Composable
fun TicketPages(file: File, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier) {
        when (val rendering = rememberRendering(file, constraints.maxWidth, TicketPdf::renderPages)) {
            Rendering.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            Rendering.Failed -> Text(stringResource(R.string.ticket_unreadable), Modifier.align(Alignment.Center))
            is Rendering.Done -> LazyColumn {
                items(rendering.value) { page -> PageImage(page) }
            }
        }
    }
}

/** The barcode alone, as wide as the screen; [onMissing] once when the PDF has none, to fall back to the PDF. */
@Composable
fun TicketCode(file: File, onMissing: () -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        when (val rendering = rememberRendering(file, constraints.maxWidth, TicketPdf::renderCode)) {
            Rendering.Loading -> CircularProgressIndicator()
            Rendering.Failed -> Text(stringResource(R.string.ticket_unreadable))
            is Rendering.Done -> {
                val code = rendering.value
                if (code == null) {
                    LaunchedEffect(file) { onMissing() }
                } else {
                    PageImage(code)
                }
            }
        }
    }
}

// Drawn at its own pixel size: no smoothing, the code's modules stay sharp.
@Composable
private fun PageImage(bitmap: Bitmap) {
    Image(
        bitmap.asImageBitmap(),
        contentDescription = null,
        modifier = Modifier.fillMaxWidth(),
        contentScale = ContentScale.FillWidth,
        filterQuality = FilterQuality.None,
    )
}

/** Full brightness while a ticket is on screen, for the inspector's scanner; the system's again after. */
@Composable
fun KeepScreenBright() {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window) {
        window.attributes = window.attributes.apply { screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL }
        onDispose {
            window.attributes = window.attributes.apply { screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE }
        }
    }
}
