package com.fernandocorreia.khepri.feature.progress.domain.model

import java.time.YearMonth

/**
 * `GET /training-stats/changes`: what moved between [month] and the month before, biggest first, at most five. Ready
 * with no items is a month much like the one before; [read] says which stretches are compared. Fetched live, never
 * stored.
 */
data class MonthlyChanges(
    val month: YearMonth,
    val units: StatsUnits,
    val state: StatsState,
    val needs: List<StatsNeed>,
    val items: List<StatChange>,
    val read: String,
)

/**
 * One change, as a fact with a direction and no verdict. Only [text] carries the size: the server writes it in the
 * person's units.
 */
data class StatChange(val key: String, val family: ChangeFamily, val direction: ChangeDirection, val text: String)

/** [Other] is a family from a later server. */
enum class ChangeFamily {
    Strength,
    Dose,
    Adherence,
    Body,
    Other,
}

/** Neither direction is good or bad. [Other] is one this build does not know: it gets a neutral mark. */
enum class ChangeDirection {
    Up,
    Down,
    Other,
}

/** The months either side of the one shown; [next] is null when it has not begun. */
data class MonthSteps(val previous: YearMonth, val next: YearMonth?)
