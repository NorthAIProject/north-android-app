package com.fernandocorreia.khepri.feature.training.ui.day

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.ExerciseArtwork
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.feature.training.domain.model.PlanDay
import com.fernandocorreia.khepri.feature.training.domain.model.TrainingNotice
import java.time.LocalDate
import java.time.LocalTime

/** Which day a screen shows. No [planId] is the followed plan; no [weekday] is the plan day's own. */
data class DayTarget(val dayIndex: Int, val planId: String? = null, val weekday: String? = null) {
    constructor(route: Route.TrainingDay) : this(route.day)

    constructor(route: Route.PlanSession) : this(route.dayIndex, route.planId, route.weekday)
}

data class DayUiState(
    val page: DayPage = DayPage.Loading,
    val notice: TrainingNotice? = null,
    /** An edit is on its way; the plan takes one at a time. */
    val isEditing: Boolean = false,
    val art: Map<String, ExerciseArtwork> = emptyMap(),
    /** How many minutes before its start the phone reminds of a workout; null while reminders are off. */
    val reminderLead: Int? = null,
)

sealed interface DayPage {
    data object Loading : DayPage

    data class Failed(val error: AppError) : DayPage

    /** The plan has no such day any more. */
    data object Gone : DayPage

    data class Content(
        val planId: String,
        val planName: String,
        /** The day it is trained on, which finishing it completes. */
        val weekday: String,
        val day: PlanDay,
        /** Edits go to the followed plan only. */
        val isFollowed: Boolean,
        val usualStart: LocalTime,
        val week: InWeek? = null,
    ) : DayPage
}

/** Where the day stands in the week being trained, when there is something to show or do about it. */
sealed interface InWeek {
    data object Completed : InWeek

    /** Its [date] has come and it is still open: it can be marked done. */
    data class Open(val date: LocalDate) : InWeek
}

/** A row whose exercise can be changed: its place, and whether the plan takes a change now. */
internal data class RowEdits(val index: Int, val isLast: Boolean, val enabled: Boolean)

sealed interface DayEvent {
    data object Back : DayEvent

    data object Retry : DayEvent

    /** The screen is shown again, perhaps after a workout the server has counted. */
    data object Reload : DayEvent

    data object StartWorkout : DayEvent

    /** Starts the workout as soon as the day is there: a reminder's button. */
    data object StartWhenReady : DayEvent

    /** The screen is no longer shown: a workout still waiting for its day is not opened over what is. */
    data object Left : DayEvent

    data object MarkDone : DayEvent

    /** No [time] takes the start time away. */
    data class StartAt(val time: LocalTime?) : DayEvent

    data class Open(val slug: String) : DayEvent

    data object Add : DayEvent

    data class Prescribe(val index: Int) : DayEvent

    data class Swap(val index: Int) : DayEvent

    data class Move(val index: Int, val up: Boolean) : DayEvent

    data class Remove(val index: Int) : DayEvent

    /** A row with a drawing is on screen. */
    data class WantArt(val slug: String) : DayEvent
}
