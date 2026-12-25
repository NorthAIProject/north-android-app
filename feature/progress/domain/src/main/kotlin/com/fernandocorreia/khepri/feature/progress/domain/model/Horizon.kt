package com.fernandocorreia.khepri.feature.progress.domain.model

import java.time.LocalDate

/** What would change: time off from today, a lighter week now, one more session a week. */
data class WhatIf(val weeksOff: Int = 0, val lighterWeek: Boolean = false, val extraSession: Boolean = false) {
    val isPlain: Boolean
        get() = this == WhatIf()

    companion object {
        const val MOST_WEEKS_OFF = 4
    }
}

/** Something missing before anything can be forecast, as progress towards enough. */
data class ForecastNeed(val text: String, val have: Int, val want: Int)

/**
 * The body on one day ahead: how tired each muscle would be, 0 to 1, and the muscles [untrained] for over two weeks by
 * then, the longest first.
 */
data class HorizonDay(
    val offsetDays: Int,
    val date: LocalDate,
    val fatigue: Map<String, Double>,
    val untrained: List<String> = emptyList(),
)

/** Where training is heading under [whatIf]: lifts first, then body weight and waist. */
data class Horizon(
    val isReady: Boolean,
    val whatIf: WhatIf,
    val needs: List<ForecastNeed>,
    val summary: List<String>,
    val disclaimer: String,
    val hasPlan: Boolean,
    val days: List<HorizonDay>,
    val forecasts: List<Forecast>,
    /** Why a lighter week is worth considering; empty when it is not. */
    val lighterWeekReasons: List<String>,
) {
    /** Every muscle tired on some day, the most tired first: an order that holds while the day changes. */
    val muscles: List<String>
        get() {
            val most = mutableMapOf<String, Double>()
            days.forEach { day -> day.fatigue.forEach { (id, tired) -> most[id] = maxOf(tired, most[id] ?: 0.0) } }
            return most.entries.filter { it.value > 0 }.sortedByDescending { it.value }.map { it.key }
        }
}

/**
 * One lift behind its [forecast]: what was logged, the oldest first, and how earlier forecasts did, the latest first.
 */
data class LiftForecast(
    val forecast: Forecast,
    val history: List<LoggedBest>,
    val past: List<PastForecast>,
    val formNote: FormNote? = null,
) {
    /**
     * The history a chart shows beside the forecast: twice as long as the forecast reaches and at least twelve weeks,
     * so that a long past does not squeeze the range into a corner. A lift left alone for longer shows all it has.
     */
    fun recent(today: LocalDate): List<LoggedBest> {
        val since = today.minusDays(maxOf(forecast.reach * 2, LEAST_DAYS).toLong())
        return history.filter { it.date >= since }.ifEmpty { history }
    }

    private companion object {
        const val LEAST_DAYS = 84
    }
}

/** The best estimated one-rep max of a day. */
data class LoggedBest(val date: LocalDate, val value: Double)

/** What the method would have forecast on [madeOn] for four weeks later, and what was then lifted. */
data class PastForecast(val madeOn: LocalDate, val predicted: Double, val lifted: Double)

/** What the last form check of the lift said; [cue] is what to work on, when there is something. */
data class FormNote(val date: LocalDate, val summary: String, val clarity: Clarity, val cue: String? = null)

/** How clearly a clip showed the lift. */
enum class Clarity {
    High,
    Medium,
    Low,
}
