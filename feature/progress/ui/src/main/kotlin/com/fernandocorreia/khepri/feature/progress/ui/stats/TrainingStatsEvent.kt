package com.fernandocorreia.khepri.feature.progress.ui.stats

import java.time.LocalDate

/** The parts of Training Stats, each its own request. Balance feeds three sections. */
enum class StatsPart {
    Changes,
    Plan,
    Strength,
    Balance,
    Body,
}

sealed interface TrainingStatsEvent {
    /** The screen appeared. A load already running is joined. */
    data object Reload : TrainingStatsEvent

    /** Pulled to refresh. */
    data object Refresh : TrainingStatsEvent

    /** Try Again under one part. */
    data class Retry(val part: StatsPart) : TrainingStatsEvent

    data object PreviousMonth : TrainingStatsEvent

    data object NextMonth : TrainingStatsEvent

    /** Sets against the plan, for the week starting on [weekStart]. */
    data class ShowWeek(val weekStart: LocalDate) : TrainingStatsEvent

    data object Back : TrainingStatsEvent

    data class OpenLift(val key: String, val name: String) : TrainingStatsEvent
}
