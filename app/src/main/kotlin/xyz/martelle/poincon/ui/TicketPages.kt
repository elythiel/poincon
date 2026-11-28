package xyz.martelle.poincon.ui

import android.graphics.Bitmap
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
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

private const val RENDER_SCALE = 2
private const val MAX_ZOOM = 5f
private const val DOUBLE_TAP_ZOOM = 2.5f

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

/**
 * The PDF drawn in-app, no viewer app, works offline: the whole page fits at first, then pinch to
 * zoom, drag to move, double tap to zoom in or back out. Rendered at twice the screen's width, so
 * it stays sharp while zoomed.
 */
@Composable
fun TicketPages(file: File, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier) {
        when (val rendering = rememberRendering(file, constraints.maxWidth * RENDER_SCALE, TicketPdf::renderPages)) {
            Rendering.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            Rendering.Failed -> Text(stringResource(R.string.ticket_unreadable), Modifier.align(Alignment.Center))
            is Rendering.Done -> Zoomable(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                    rendering.value.forEach { page ->
                        Image(
                            page.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentScale = ContentScale.Fit,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Pinch and double-tap zoom over [content], laid out at the box's size. The point under the
 * fingers stays under them, and the content never leaves the box.
 */
@Composable
private fun Zoomable(modifier: Modifier, content: @Composable () -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }

    fun clamp(candidate: Offset, atScale: Float): Offset {
        val maxX = (atScale - 1) * size.width / 2
        val maxY = (atScale - 1) * size.height / 2
        return Offset(candidate.x.coerceIn(-maxX, maxX), candidate.y.coerceIn(-maxY, maxY))
    }

    /** Scales to [target] keeping [focus] (a point in the box) still on screen. */
    fun zoomTo(target: Float, focus: Offset, pan: Offset = Offset.Zero) {
        val newScale = target.coerceIn(1f, MAX_ZOOM)
        val center = Offset(size.width / 2f, size.height / 2f)
        val fromCenter = focus - center
        offset = clamp(fromCenter - (fromCenter - offset) * (newScale / scale) + pan, newScale)
        scale = newScale
    }

    Box(
        modifier
            .clipToBounds()
            .onSizeChanged { size = it }
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { tap -> if (scale > 1f) zoomTo(1f, tap) else zoomTo(DOUBLE_TAP_ZOOM, tap) })
            }
            .pointerInput(Unit) {
                detectTransformGestures { centroid, pan, zoom, _ -> zoomTo(scale * zoom, centroid, pan) }
            },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        ) {
            content()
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
