package xyz.martelle.poincon.ticket

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.ReaderException
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.io.File
import java.io.IOException
import kotlin.math.max

/** What the app reads from a ticket PDF: its first page holds everything. Blocking: call off the main thread. */
object TicketPdf {

    fun readValidity(file: File): Validity? = try {
        withFirstPage(file) { page -> Validity.parse(page.textContents.joinToString("\n") { it.text }) }
    } catch (e: IOException) {
        null
    }

    /** Every page at [widthPx], for the full view. */
    fun renderPages(file: File, widthPx: Int): List<Bitmap> =
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                (0 until renderer.pageCount).map { index ->
                    renderer.openPage(index).use { page ->
                        val heightPx = widthPx * page.height / page.width
                        whiteBitmap(widthPx, heightPx).also { page.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY) }
                    }
                }
            }
        }

    /**
     * The ticket's barcode alone (an Aztec code today), drawn square at [sizePx] straight from the PDF:
     * the code is only located, never decoded and redrawn, so the inspector scans exactly the original.
     * Null when no code is found on the first page.
     */
    fun renderCode(file: File, sizePx: Int): Bitmap? = withFirstPage(file) { page ->
        // Locate on a scan-sized render, in page points (1/72 inch).
        val scale = SCAN_WIDTH_PX.toFloat() / page.width
        val scan = whiteBitmap(SCAN_WIDTH_PX, (page.height * scale).toInt())
        page.render(scan, null, Matrix().apply { postScale(scale, scale) }, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        val pixels = IntArray(scan.width * scan.height).also { scan.getPixels(it, 0, scan.width, 0, 0, scan.width, scan.height) }
        val points = try {
            MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(scan.width, scan.height, pixels))), HINTS)
                .resultPoints.filterNotNull()
        } catch (e: ReaderException) {
            return@withFirstPage null
        } finally {
            scan.recycle()
        }
        if (points.size < 3) return@withFirstPage null

        val left = points.minOf { it.x } / scale
        val top = points.minOf { it.y } / scale
        val right = points.maxOf { it.x } / scale
        val bottom = points.maxOf { it.y } / scale
        // Aztec points are the symbol's corners, QR points its finder patterns' centers: the margin covers both, plus a quiet zone.
        val side = max(right - left, bottom - top) * (1 + 2 * MARGIN)
        val originX = (left + right - side) / 2
        val originY = (top + bottom - side) / 2
        val zoom = sizePx / side
        whiteBitmap(sizePx, sizePx).also {
            page.render(it, null, Matrix().apply { postTranslate(-originX, -originY); postScale(zoom, zoom) }, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        }
    }

    private fun <T> withFirstPage(file: File, block: (PdfRenderer.Page) -> T): T =
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { renderer -> renderer.openPage(0).use(block) }
        }

    // PDF pages are transparent: white first, or the text vanishes on a dark theme.
    private fun whiteBitmap(width: Int, height: Int) =
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }

    private const val SCAN_WIDTH_PX = 1600
    private const val MARGIN = 0.12f
    private val HINTS = mapOf(
        DecodeHintType.TRY_HARDER to true,
        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.AZTEC, BarcodeFormat.QR_CODE, BarcodeFormat.DATA_MATRIX),
    )
}
