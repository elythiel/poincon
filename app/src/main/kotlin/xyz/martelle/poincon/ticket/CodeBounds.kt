package xyz.martelle.poincon.ticket

import kotlin.math.max

/** Where the barcode sits on the page, in PDF points from the top-left corner. */
data class CodeBounds(val left: Float, val top: Float, val right: Float, val bottom: Float) {

    val side: Float get() = max(right - left, bottom - top)
    val centerX: Float get() = (left + right) / 2
    val centerY: Float get() = (top + bottom) / 2

    /** Wider by [fraction] of the side on every edge. */
    fun grownBy(fraction: Float): CodeBounds {
        val delta = side * fraction
        return CodeBounds(left - delta, top - delta, right + delta, bottom + delta)
    }

    companion object {
        fun around(points: List<Pair<Float, Float>>) = CodeBounds(
            points.minOf { it.first },
            points.minOf { it.second },
            points.maxOf { it.first },
            points.maxOf { it.second },
        )

        /** « left top right bottom », or « - » when the PDF has no code, so the search is not run again. */
        fun encode(bounds: CodeBounds?): String = bounds?.let { "${it.left} ${it.top} ${it.right} ${it.bottom}" } ?: "-"

        fun decode(text: String): CodeBounds? {
            val values = text.trim().split(' ').mapNotNull(String::toFloatOrNull)
            return if (values.size == 4) CodeBounds(values[0], values[1], values[2], values[3]) else null
        }
    }
}
