package com.fernandocorreia.khepri.feature.progress.domain.model

import java.time.LocalDate

/**
 * `GET /training-stats/strength`: the most trained lifts, most trained first, each with its estimated max by training
 * day, and the days the plan changed inside the window. [range] is null when the server answered for a window this
 * build does not know. Fetched live, never stored.
 */
data class StrengthStats(
    val range: StatsRange?,
    val units: StatsUnits,
    val lifts: List<LiftHistory>,
    val revisions: List<PlanRevision>,
)

/**
 * One lift looking back. [points] are the training days inside the window, oldest first, sent whatever the [state];
 * [sessionsSinceRecord] and [status] are read over the last year and the last eight weeks, not the window.
 */
data class LiftHistory(
    val key: String,
    val name: String,
    val slug: String?,
    val status: LiftStatus,
    val statusText: String,
    val sessionsSinceRecord: Int,
    val slopePctPerWeek: Double?,
    val state: StatsState,
    val needs: List<StatsNeed>,
    val points: List<LiftPoint>,
    val read: String,
) {
    /**
     * Whether the line is drawn. A lift with a state draws from two points. One short of data draws from
     * [POINTS_WORTH_DRAWING]: the state asks for six sessions in the last six weeks, which a lift trained once a week
     * misses with months of points behind it, and that history is still worth seeing.
     */
    val showsLine: Boolean
        get() = points.size >= if (state.isShort) POINTS_WORTH_DRAWING else LINE_POINTS

    companion object {
        const val POINTS_WORTH_DRAWING = 6
        private const val LINE_POINTS = 2
    }
}

/** [isRecord] marks a day holding a personal record, by the rule the records list uses. */
data class LiftPoint(val date: LocalDate, val e1rmKg: Double, val isRecord: Boolean)

/** Horizon's reading of a lift. [Other] is a status from a later server: shown by its text, with no symbol. */
enum class LiftStatus {
    Progressing,
    Holding,
    Plateau,
    Sliding,
    Insufficient,
    Other,
}

/**
 * `GET /training-stats/strength/{key}/rep-records`: the heaviest loaded set at each rep count from 1 to 12, fewest reps
 * first, over everything logged. A rep count never done has no row.
 */
data class RepRecords(val units: StatsUnits, val key: String, val name: String, val rows: List<RepRecord>)

/** [date] is the first day [weightKg] was done for [reps]. */
data class RepRecord(val reps: Int, val weightKg: Double, val date: LocalDate)
