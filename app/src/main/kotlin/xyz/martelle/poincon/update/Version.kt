package xyz.martelle.poincon.update

/** A dotted version, « 1.2.3 », compared part by part; missing parts count as 0 (« 1.2 » = « 1.2.0 »). */
data class Version(val parts: List<Int>) : Comparable<Version> {

    override fun compareTo(other: Version): Int {
        for (index in 0 until maxOf(parts.size, other.parts.size)) {
            val compared = parts.getOrElse(index) { 0 }.compareTo(other.parts.getOrElse(index) { 0 })
            if (compared != 0) return compared
        }
        return 0
    }

    override fun toString(): String = parts.joinToString(".")

    companion object {
        /** From a tag or a version name: « v1.2.3 », « 1.2.3 », « 1.2.3-debug ». Null when not dotted numbers. */
        fun parse(text: String): Version? {
            val numbers = text.trim().removePrefix("v").substringBefore('-').split('.')
            val parts = numbers.map { it.toIntOrNull()?.takeIf { part -> part >= 0 } ?: return null }
            return Version(parts)
        }
    }
}
