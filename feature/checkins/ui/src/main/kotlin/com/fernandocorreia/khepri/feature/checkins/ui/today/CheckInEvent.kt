package com.fernandocorreia.khepri.feature.checkins.ui.today

sealed interface CheckInEvent {
    /** Pull to refresh: shows the indicator while it runs. */
    data object Refresh : CheckInEvent

    /** A nudge's or a link's mood (1 to 5) for a check-in not filed yet. Ignored once today's is filed, as iOS. */
    data class PresetMood(val mood: Int) : CheckInEvent

    /** Opens today's check-in in the form, filled; the celebration and note go away. */
    data object Edit : CheckInEvent

    /** Opens an earlier day's check-in in its own sheet. */
    data class EditEarlier(val id: String) : CheckInEvent

    data class DeleteEarlier(val id: String) : CheckInEvent

    /** The coach's note was tapped: closes the sheet, as iOS, and opens Coach. */
    data object OpenCoach : CheckInEvent

    /** The section's Back. */
    data object Back : CheckInEvent

    /** The sheet's Done: closes the sheet if it is still up, so a second tap never pops the screen under it. */
    data object Done : CheckInEvent

    /** What the form asks for, today's or an earlier day's. */
    sealed interface Form : CheckInEvent

    /** Files the form. Ignored while a save runs, so a double tap saves once. */
    data object Save : Form

    /** The goal picker's menu opened or closed. */
    data class GoalMenu(val open: Boolean) : Form

    /** A change to one field of the form. */
    sealed interface Field : Form

    data class MoodChanged(val value: Int) : Field

    data class EnergyChanged(val value: Int) : Field

    /** Null clears the answer. */
    data class StressChanged(val value: Int?) : Field

    /** Null clears the answer. */
    data class SleepQualityChanged(val value: Int?) : Field

    data class WinsChanged(val value: String) : Field

    data class ChallengesChanged(val value: String) : Field

    data class NotesChanged(val value: String) : Field

    data class TagsChanged(val value: String) : Field

    /** Null is no goal. */
    data class GoalChanged(val goalId: String?) : Field
}
