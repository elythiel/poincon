package xyz.martelle.poincon.ticket

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/** The days a ticket can be used, both included, as printed on the PDF. */
data class Validity(val from: LocalDate, val until: LocalDate) {

    operator fun contains(day: LocalDate): Boolean = day in from..until

    /** The month, when the ticket covers exactly one calendar month (the monthly subscription). */
    val month: YearMonth?
        get() = YearMonth.from(from).takeIf { from.dayOfMonth == 1 && until == it.atEndOfMonth() }

    companion object {
        private val PRINTED = Regex("""Utilisable du (\d{2}/\d{2}/\d{4}) au (\d{2}/\d{2}/\d{4})""")
        private val PRINTED_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy")

        /** From the PDF's text: « Utilisable du 01/12/2026 au 31/12/2026 ». */
        fun parse(text: String): Validity? {
            val match = PRINTED.find(text) ?: return null
            return runCatching {
                Validity(LocalDate.parse(match.groupValues[1], PRINTED_DATE), LocalDate.parse(match.groupValues[2], PRINTED_DATE))
            }.getOrNull()?.takeIf { it.from <= it.until }
        }

        fun encode(validity: Validity?): String = validity?.let { "${it.from} ${it.until}" } ?: "-"

        fun decode(text: String): Validity? {
            val parts = text.trim().split(' ')
            if (parts.size != 2) return null
            return runCatching { Validity(LocalDate.parse(parts[0]), LocalDate.parse(parts[1])) }.getOrNull()
        }
    }
}
