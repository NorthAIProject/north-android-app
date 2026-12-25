package com.fernandocorreia.khepri.feature.reviews.ui.weekly

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.reviews.domain.model.RankedGoal
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeekDraft
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeekVolume
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeeklyReview

/** The review's four short steps, in order. */
enum class WeekStep {
    Week,
    Priorities,
    Goals,
    Training,
}

/**
 * [draft] is null until there is a review to start it from. [start] is the draft with nothing changed: as it was read,
 * or as it was last [saved].
 */
data class WeeklyReviewUiState(
    val page: PageState<WeeklyReview> = PageState(),
    val step: WeekStep = WeekStep.Week,
    val draft: WeekDraft? = null,
    val start: WeekDraft? = null,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val error: AppError? = null,
) {
    val review: WeeklyReview?
        get() = (page.content as? Loadable.Content)?.value

    /** Something would be lost with the sheet, or is on its way. */
    val isHeld: Boolean
        get() = saving || (draft != null && draft != start)

    /** Nothing was changed since it was saved. */
    val isDone: Boolean
        get() = saved && draft == start

    /** The goals in the order chosen. */
    val goals: List<RankedGoal>
        get() {
            val active = review?.goals.orEmpty().associateBy { it.id }
            return draft?.goalOrder.orEmpty().mapNotNull(active::get)
        }
}

sealed interface WeeklyReviewEvent {
    data object Next : WeeklyReviewEvent

    /** To the step before, or out of the first one. */
    data object Back : WeeklyReviewEvent

    data class Prioritize(val place: Int, val text: String) : WeeklyReviewEvent

    /** Puts the goal [id] at [place]. */
    data class Move(val id: String, val place: Int) : WeeklyReviewEvent

    data class PickVolume(val volume: WeekVolume) : WeeklyReviewEvent

    data object Save : WeeklyReviewEvent

    data object Retry : WeeklyReviewEvent

    data object Close : WeeklyReviewEvent
}
