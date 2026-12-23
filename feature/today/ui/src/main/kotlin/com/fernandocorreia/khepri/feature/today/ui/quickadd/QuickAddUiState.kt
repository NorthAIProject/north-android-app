package com.fernandocorreia.khepri.feature.today.ui.quickadd

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.ui.capture.CaptureEvent
import com.fernandocorreia.khepri.core.ui.capture.CaptureStep
import com.fernandocorreia.khepri.core.ui.capture.CaptureUiState
import com.fernandocorreia.khepri.feature.today.domain.model.DayAmounts
import com.fernandocorreia.khepri.feature.today.domain.model.DayEntry
import com.fernandocorreia.khepri.feature.today.domain.model.DayMilestone
import java.time.LocalDate

/** The parts of the sheet that log. Each has one write under way at most, so a double tap logs once. */
enum class AddSection {
    Water,
    Caffeine,
    Supplements,
    ScreenTime,
    Trackers,
}

val DayEntry.section: AddSection
    get() =
        when (this) {
            is DayEntry.Water -> AddSection.Water
            is DayEntry.Caffeine,
            is DayEntry.CaffeineAmount -> AddSection.Caffeine
            is DayEntry.Supplement -> AddSection.Supplements
            is DayEntry.ScreenTime -> AddSection.ScreenTime
            is DayEntry.NewTracker,
            is DayEntry.TrackerDone -> AddSection.Trackers
        }

/** What became of the last thing added in a section. */
sealed interface AddNote {
    data object Sending : AddNote

    /** [label] names a tracker, whose entry carries only its id. */
    data class Logged(val entry: DayEntry, val label: String? = null) : AddNote

    data class Refused(val error: AppError) : AddNote
}

/** What is typed and chosen but not added yet. It survives process death. */
data class QuickAddForm(
    val water: String = "",
    val caffeine: String = "",
    val drink: String = "",
    val supplement: String = SupplementPreset.entries.first().key,
    val count: Int = 1,
    /** The whole day's minutes; null until changed, when it is what the day has. */
    val screenTime: Int? = null,
    val tracker: String = "",
    /** Today when none was picked. */
    val lastDone: LocalDate? = null,
) {
    val waterMl: Int?
        get() = DayAmounts.typed(water, DayAmounts.WaterMl)

    val caffeineMg: Int?
        get() = DayAmounts.typed(caffeine, DayAmounts.CaffeineMg)
}

data class QuickAddUiState(
    val today: LocalDate,
    val form: QuickAddForm = QuickAddForm(),
    val notes: Map<AddSection, AddNote> = emptyMap(),
    val trackers: List<DayMilestone> = emptyList(),
    /** Today's screen time so far, in minutes: saving replaces it. */
    val screenSoFar: Int = 0,
    val capture: CaptureUiState = CaptureUiState(),
) {
    val screenTime: Int
        get() = form.screenTime ?: screenSoFar

    fun canAdd(section: AddSection): Boolean = notes[section] != AddNote.Sending

    /** Something is on its way: the sheet waits for it, so that a refusal is seen. */
    val isAdding: Boolean
        get() = notes.containsValue(AddNote.Sending) || capture.step == CaptureStep.Logging
}

sealed interface QuickAddEvent {
    data class Change(val form: QuickAddForm) : QuickAddEvent

    /** Adds a preset, or marks a tracker done. */
    data class Add(val entry: DayEntry) : QuickAddEvent

    /** Adds what the form holds for [section]. */
    data class AddTyped(val section: AddSection) : QuickAddEvent

    data class Capture(val event: CaptureEvent) : QuickAddEvent

    /** Closes the sheet and opens the full screen of something it only skims. */
    data class Open(val destination: AppDestination) : QuickAddEvent

    data object Done : QuickAddEvent
}
