package com.fernandocorreia.khepri.feature.progress.domain.model

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/**
 * The numbers of a new check, as typed: a half-written "82," stays as it is, and either decimal mark reads. A blank one
 * was not measured. [measuredOn] is null until the person picks a date: the server then takes its own today, which is
 * the day where the account lives and not always where the phone is.
 */
data class CheckDraft(
    val measuredOn: LocalDate? = null,
    val typed: Map<Measure, String> = emptyMap(),
    /** The estimate some of the numbers came from; null when all were typed. */
    val assist: Assist? = null,
) {
    data class Assist(val clarity: Clarity, val notes: String)

    /**
     * What an estimate did to the draft: the empty fields it [filled], and those it left because a number was there.
     */
    data class Applied(val draft: CheckDraft, val clarity: Clarity, val notes: String, val filled: Int, val kept: Int)

    /** Typed, but not a number: nothing is saved until these are put right. */
    val invalid: Set<Measure>
        get() = Measure.entries.filterTo(mutableSetOf()) { !typed[it].isNullOrBlank() && number(it) == null }

    val hasNumber: Boolean
        get() = Measure.entries.any { number(it) != null }

    fun number(measure: Measure): Double? =
        typed[measure]?.trim()?.replace(',', '.')?.takeIf(NUMBER::matches)?.toDoubleOrNull()

    fun with(measure: Measure, text: String): CheckDraft = copy(typed = typed + (measure to text))

    /** Fills the fields without a number from [estimate], written with the language's [decimalMark]. */
    fun apply(estimate: PhotoEstimate, decimalMark: Char): Applied {
        val guesses = Measure.ESTIMATED.mapNotNull { at -> estimate.values[at]?.takeIf { it > 0 }?.let { at to it } }
        val (kept, open) = guesses.partition { (measure) -> number(measure) != null }
        val filled = open.associate { (measure, guess) -> measure to written(guess, decimalMark) }
        val draft =
            if (filled.isEmpty()) this
            else copy(typed = typed + filled, assist = Assist(estimate.clarity, estimate.notes))
        return Applied(draft, estimate.clarity, estimate.notes, filled.size, kept.size)
    }

    private fun written(value: Double, decimalMark: Char): String =
        BigDecimal.valueOf(value)
            .setScale(1, RoundingMode.HALF_EVEN)
            .stripTrailingZeros()
            .toPlainString()
            .replace('.', decimalMark)

    private companion object {
        val NUMBER = Regex("""[-+]?(\d+\.?\d*|\.\d+)""")
    }
}
