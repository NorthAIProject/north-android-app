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

enum class AddPicker {
    Supplement,
    LastDone,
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
    /** The whole day's minutes, for [QuickAddUiState.today] only; null until changed, when it is what the day has. */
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

fun QuickAddForm.with(edit: QuickAddEvent.Edit): QuickAddForm =
    when (edit) {
        is QuickAddEvent.WaterText -> copy(water = edit.text)
        is QuickAddEvent.CaffeineText -> copy(caffeine = edit.text)
        is QuickAddEvent.DrinkName -> copy(drink = edit.text)
        is QuickAddEvent.SupplementPicked -> copy(supplement = edit.key)
        is QuickAddEvent.SupplementCount -> copy(count = edit.count)
        is QuickAddEvent.ScreenTimeSet -> copy(screenTime = edit.minutes)
        is QuickAddEvent.TrackerName -> copy(tracker = edit.text)
        is QuickAddEvent.LastDonePicked -> copy(lastDone = edit.date)
    }

data class QuickAddUiState(
    val today: LocalDate,
    val form: QuickAddForm = QuickAddForm(),
    val notes: Map<AddSection, AddNote> = emptyMap(),
    val trackers: List<DayMilestone> = emptyList(),
    /** Today's screen time so far, in minutes: saving replaces it. Null while the day is not known. */
    val screenSoFar: Int? = null,
    val picker: AddPicker? = null,
    val capture: CaptureUiState = CaptureUiState(),
) {
    val screenTime: Int
        get() = form.screenTime ?: screenSoFar ?: 0

    /** Not before the day is known or a time is set: saving would put 0 over what the day has. */
    val canSaveScreenTime: Boolean
        get() = canAdd(AddSection.ScreenTime) && (form.screenTime ?: screenSoFar) != null

    fun canAdd(section: AddSection): Boolean = notes[section] != AddNote.Sending

    /** Something is on its way: the sheet waits for it, so that a refusal is seen. */
    val isAdding: Boolean
        get() = notes.containsValue(AddNote.Sending) || capture.step == CaptureStep.Logging
}

sealed interface QuickAddEvent {
    /** One field changed. The rest of the form stays as it is by then, not as it was when the field was drawn. */
    sealed interface Edit : QuickAddEvent

    data class WaterText(val text: String) : Edit

    data class CaffeineText(val text: String) : Edit

    data class DrinkName(val text: String) : Edit

    data class SupplementPicked(val key: String) : Edit

    data class SupplementCount(val count: Int) : Edit

    data class ScreenTimeSet(val minutes: Int) : Edit

    data class TrackerName(val text: String) : Edit

    data class LastDonePicked(val date: LocalDate) : Edit

    /** Opens a picker, or closes the one that is open. */
    data class Show(val picker: AddPicker?) : QuickAddEvent

    /** Adds a preset, or marks a tracker done. */
    data class Add(val entry: DayEntry) : QuickAddEvent

    /** Adds what the form holds for [section]. */
    data class AddTyped(val section: AddSection) : QuickAddEvent

    data class Capture(val event: CaptureEvent) : QuickAddEvent

    /** Closes the sheet and opens the full screen of something it only skims. */
    data class Open(val destination: AppDestination) : QuickAddEvent

    data object Done : QuickAddEvent
}
