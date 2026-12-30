package com.fernandocorreia.khepri.feature.today.ui.today

import com.fernandocorreia.khepri.feature.today.ui.myday.DayCardKind

sealed interface TodayEvent {
    /** Pull to refresh: shows the indicator while it runs. */
    data object Refresh : TodayEvent

    /** Back in the foreground, or the tab re-selected: refresh without the indicator. */
    data object Reload : TodayEvent

    data object PreviousDay : TodayEvent

    /** Steps one day on, past today too, as iOS. */
    data object NextDay : TodayEvent

    data object GoToToday : TodayEvent

    data object OpenNextStep : TodayEvent

    /** Opens the check-in, closing a card sheet first so it does not cover it. */
    data object OpenCheckIn : TodayEvent

    data object OpenQuickAdd : TodayEvent

    data object OpenBody : TodayEvent

    data object OpenRecap : TodayEvent

    data object OpenFitness : TodayEvent

    /** The first week's small thing is done today. */
    data object MarkFirstWeekDone : TodayEvent

    data object OpenFirstWeekReview : TodayEvent

    /** Answers the coach's message with one of the actions it offers. */
    data class AnswerOutreach(val action: String) : TodayEvent

    /** Takes the lighter day, or keeps the plan. */
    data class ChooseLighter(val lighter: Boolean) : TodayEvent

    /** Opens [kind]'s sheet. */
    data class OpenCard(val kind: DayCardKind) : TodayEvent

    /** Closes the open sheet. */
    data object CloseCard : TodayEvent

    /**
     * Starts a fast of [hours] from the fast sheet, on any day as iOS. Ignored during today's fast or while one saves.
     */
    data class StartFast(val hours: Int) : TodayEvent

    /** Opens a timeline entry's link; a path this build does not map does nothing. */
    data class OpenLink(val href: String) : TodayEvent

    /** Ends the running fast. Ignored off today, with no running fast, or while one is saving. */
    data object StopFast : TodayEvent
}
