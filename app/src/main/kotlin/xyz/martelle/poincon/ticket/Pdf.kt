package xyz.martelle.poincon.ticket

object Pdf {
    private val SIGNATURE = "%PDF-".encodeToByteArray()

    /** The PDF header may follow some junk bytes, but must start within the first kilobyte. */
    fun looksLikePdf(bytes: ByteArray): Boolean {
        val lastStart = minOf(1024, bytes.size - SIGNATURE.size)
        return (0..lastStart).any { start -> SIGNATURE.indices.all { bytes[start + it] == SIGNATURE[it] } }
    }
}
