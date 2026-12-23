package com.fernandocorreia.khepri.feature.training.ui.week

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.feature.training.domain.model.PlanSummary
import com.fernandocorreia.khepri.feature.training.domain.model.SessionChoice
import com.fernandocorreia.khepri.feature.training.domain.model.Week

data class WeekEditorUiState(
    val next: Boolean = false,
    /** Every saved plan, the followed one first. */
    val plans: List<PlanSummary> = emptyList(),
    /** The plan whose sessions fill the days. */
    val sourceId: String? = null,
    val weekdays: Set<String> = emptySet(),
    /** How many days were asked for; the days themselves follow with the answer. */
    val count: Int = 0,
    /** Days given a session of their own, by weekday. */
    val pinned: Map<String, SessionChoice> = emptyMap(),
    /** The week these choices make; null until the first one was read. */
    val week: Week? = null,
    /** Other plans built for this many days. */
    val matching: List<PlanSummary> = emptyList(),
    /** A week is being read or worked out. */
    val asking: Boolean = true,
    val saving: Boolean = false,
    val error: AppError? = null,
) {
    /** The days already trained, which stay in the week. */
    val trained: Set<String>
        get() = week?.sessions.orEmpty().filter { it.completed }.mapTo(mutableSetOf()) { it.weekday }

    /** Not while an answer is on its way: what would be saved is not on screen yet. */
    val canSave: Boolean
        get() = week != null && !asking && !saving
}

sealed interface WeekEditorEvent {
    data class ShowWeek(val next: Boolean) : WeekEditorEvent

    data class Count(val days: Int) : WeekEditorEvent

    data class Toggle(val weekday: String) : WeekEditorEvent

    data class Source(val planId: String) : WeekEditorEvent

    /** Takes a plan built for the chosen number of days, and its days with it. */
    data class UseMatching(val plan: PlanSummary) : WeekEditorEvent

    /** No [choice] leaves the day to the plan's next session. */
    data class Pin(val weekday: String, val choice: SessionChoice?) : WeekEditorEvent

    data object Retry : WeekEditorEvent

    data object UsualWeek : WeekEditorEvent

    data object Save : WeekEditorEvent

    data object Cancel : WeekEditorEvent
}
