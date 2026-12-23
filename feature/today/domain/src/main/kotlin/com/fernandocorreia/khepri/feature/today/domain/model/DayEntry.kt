package com.fernandocorreia.khepri.feature.today.domain.model

import java.time.LocalDate

/** One thing added to today, from Quick Add. Presets go by the server's key, never by their name on screen. */
sealed interface DayEntry {
    data class Water(val ml: Int) : DayEntry

    data class Caffeine(val preset: String) : DayEntry

    /** A drink no preset covers. */
    data class CaffeineAmount(val mg: Int, val name: String?) : DayEntry

    data class Supplement(val preset: String, val count: Int) : DayEntry

    /** The whole day's: it replaces what was there. */
    data class ScreenTime(val minutes: Int) : DayEntry

    data class NewTracker(val name: String, val lastDone: LocalDate) : DayEntry

    data class TrackerDone(val id: String) : DayEntry
}

/**
 * What may be typed by hand. Wide enough for a big bottle or a strong pre-workout, narrow enough that a stray zero is
 * refused before it skews a week of totals (iOS `TypedAmount`).
 */
object DayAmounts {
    val WaterMl = 1..5000
    val CaffeineMg = 1..1000
    val Supplements = 1..20

    /** The whole number in [text], in any script's digits, when it is in [range]. */
    fun typed(text: String, range: IntRange): Int? = text.trim().toIntOrNull()?.takeIf { it in range }
}
