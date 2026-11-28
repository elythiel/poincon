package xyz.martelle.poincon.ticket

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.aztec.detector.Detector as AztecDetector
import java.io.File
import java.io.IOException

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
     * Null when no code is found on the first page. The location is searched once, then cached
     * beside the PDF (`<name>.code`, in page points).
     */
    fun renderCode(file: File, sizePx: Int): Bitmap? = withFirstPage(file) { page ->
        val cache = File(file.path + ".code")
        val code = if (cache.exists()) CodeBounds.decode(cache.readText()) else locateCode(page).also { cache.writeText(CodeBounds.encode(it)) }
        code ?: return@withFirstPage null
        // Only the code is drawn, clipped to its bounds: whatever sits next to it on the page stays
        // out. The quiet zone scanners expect is blank bitmap around it, not page content.
        val inner = code.grownBy(BOUNDS_TOLERANCE)
        val side = inner.side * (1 + 2 * QUIET_ZONE)
        val originX = inner.centerX - side / 2
        val originY = inner.centerY - side / 2
        val zoom = sizePx / side
        val clip = Rect(
            ((inner.left - originX) * zoom).toInt(),
            ((inner.top - originY) * zoom).toInt(),
            ((inner.right - originX) * zoom).toInt(),
            ((inner.bottom - originY) * zoom).toInt(),
        )
        whiteBitmap(sizePx, sizePx).also {
            page.render(it, clip, Matrix().apply { postTranslate(-originX, -originY); postScale(zoom, zoom) }, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        }
    }

    /**
     * ZXing's Aztec detector looks for the bull's eye from the image's center, and the code sits in a
     * corner of the page: windows about twice the code's size slide over a page render until one holds
     * it near its center. A QR code, found anywhere, is tried on the whole page first.
     */
    private fun locateCode(page: PdfRenderer.Page): CodeBounds? {
        val scale = SCAN_WIDTH_PX.toFloat() / page.width
        val scan = whiteBitmap(SCAN_WIDTH_PX, (page.height * scale).toInt())
        page.render(scan, null, Matrix().apply { postScale(scale, scale) }, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        val width = scan.width
        val height = scan.height
        val pixels = IntArray(width * height).also { scan.getPixels(it, 0, width, 0, 0, width, height) }
        scan.recycle()
        val source = RGBLuminanceSource(width, height, pixels)

        val qr = try {
            QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source)), QR_HINTS).resultPoints.filterNotNull()
        } catch (e: ReaderException) {
            null
        }
        if (qr != null && qr.size >= 3) {
            // Finder pattern centers sit 3.5 modules inside the code: widen by about that much.
            return CodeBounds.around(qr.map { it.x / scale to it.y / scale }).grownBy(QR_FINDER_INSET)
        }

        // A detected window covers codes from half to about three quarters of its size: two sizes, with
        // steps of a third so that some window always has the code within a sixth of its center.
        for (fraction in WINDOW_FRACTIONS) {
            val window = (width * fraction).toInt()
            val step = window / 3
            for (y in positions(height, window, step)) {
                for (x in positions(width, window, step)) {
                    val corners = try {
                        AztecDetector(HybridBinarizer(source.crop(x, y, window, window)).blackMatrix).detect(false).points
                    } catch (e: ReaderException) {
                        continue
                    }
                    return CodeBounds.around(corners.map { (x + it.x) / scale to (y + it.y) / scale })
                }
            }
        }
        return null
    }

    /** Window origins from 0 to the far edge, the last one flush with it. */
    private fun positions(length: Int, window: Int, step: Int): List<Int> =
        if (window >= length) listOf(0) else ((0 until length - window step step) + (length - window)).distinct()

    private fun <T> withFirstPage(file: File, block: (PdfRenderer.Page) -> T): T =
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { renderer -> renderer.openPage(0).use(block) }
        }

    // PDF pages are transparent: white first, or the text vanishes on a dark theme.
    private fun whiteBitmap(width: Int, height: Int) =
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }

    private const val SCAN_WIDTH_PX = 1600
    /** The detected corners can fall a hair inside the code's edge modules: never clip those. */
    private const val BOUNDS_TOLERANCE = 0.02f
    private const val QUIET_ZONE = 0.08f
    private const val QR_FINDER_INSET = 0.15f
    private val WINDOW_FRACTIONS = listOf(0.48f, 0.32f)
    private val QR_HINTS = mapOf(DecodeHintType.TRY_HARDER to true)
}
