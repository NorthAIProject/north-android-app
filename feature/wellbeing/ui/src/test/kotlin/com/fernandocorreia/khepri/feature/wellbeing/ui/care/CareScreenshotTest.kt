package com.fernandocorreia.khepri.feature.wellbeing.ui.care

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher.Companion.expectValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Care
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Water
import com.fernandocorreia.khepri.feature.wellbeing.ui.WellbeingShots
import com.fernandocorreia.khepri.feature.wellbeing.ui.care.sheets.HabitContent
import com.fernandocorreia.khepri.feature.wellbeing.ui.care.sheets.HabitUiState
import com.fernandocorreia.khepri.feature.wellbeing.ui.care.sheets.ReminderContent
import com.fernandocorreia.khepri.feature.wellbeing.ui.care.sheets.ReminderUiState
import com.fernandocorreia.khepri.feature.wellbeing.ui.care.sheets.SleepContent
import com.fernandocorreia.khepri.feature.wellbeing.ui.care.sheets.SleepUiState
import java.time.DayOfWeek
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CareScreenshotTest : WellbeingShots() {
    private var state by mutableStateOf(CareUiState(PageState(Loadable.Content(previewCare)), amount = "330"))
    private val events = mutableListOf<CareEvent>()

    private fun showCare() = show { CareContent(state, onEvent = { events += it }) }

    @Test
    @Config(qualifiers = "w360dp-h1700dp-xhdpi")
    fun `a full day`() {
        showCare()
        shots.capture("care")
        shots.appearance = Appearance.Dark
        shots.capture("care_dark")
    }

    @Test
    @Config(qualifiers = "w360dp-h3200dp-xhdpi")
    fun `a full day in large Portuguese text`() {
        showCare()
        large("care_2x_pt_pt")
    }

    @Test
    @Config(qualifiers = "w360dp-h1000dp-xhdpi")
    fun `a day with nothing in it, waiting, failed, and a refusal beside what was asked`() {
        val empty = Care(Water(0, 2500, emptyList()), null, emptyList(), emptyList(), emptyList(), emptyList())
        state = CareUiState(PageState(Loadable.Content(empty)))
        showCare()
        shots.capture("care_empty")
        state = CareUiState(PageState(Loadable.Loading))
        shots.capture("care_loading")
        state = CareUiState(PageState(Loadable.Failed(offline)))
        shots.capture("care_failed")
        state =
            CareUiState(
                PageState(Loadable.Content(previewCare)),
                pending = setOf(CareUiState.WATER),
                refusal = CareRefusal(CarePart.Water, AppError.FieldValidation("Too much for one day.", emptyMap())),
            )
        shots.capture("care_refused")
    }

    @Test
    @Config(qualifiers = "w360dp-h1700dp-xhdpi")
    fun `rows say what they are and what can be done to them`() {
        state = state.copy(pending = setOf("read"))
        showCare()
        compose
            .onNodeWithTag("care-habit-stretch")
            .assert(expectValue(SemanticsProperties.StateDescription, "Done"))
            .assert(expectValue(SemanticsProperties.ToggleableState, ToggleableState.On))
            .assertTextContains("4-day streak")
        compose.onNodeWithTag("care-habit-read").assertIsNotEnabled()
        compose
            .onNodeWithTag("care-reminder-tea")
            .assert(expectValue(SemanticsProperties.ToggleableState, ToggleableState.Off))
        tap("care-reminder-tea")
        tap("care-habit-stretch")
        tap("care-water-500")
        tap("care-amount-add")
        tap("care-drink-glass-options")
        tap("care-undo-drink")
        tap("care-habit-call-options")
        tap("care-delete-habit")
        tap("care-reminder-protein-options")
        tap("care-delete-reminder")
        val expected =
            listOf(
                CareEvent.SwitchReminder("tea", on = true),
                CareEvent.MarkHabit("stretch", done = false),
                CareEvent.Drink(500),
                CareEvent.DrinkAmount,
                CareEvent.UndoDrink("glass"),
                CareEvent.DeleteHabit("call"),
                CareEvent.DeleteReminder("protein"),
            )
        assertEquals(expected, events)
    }

    private fun showForm(form: @Composable () -> Unit) = show {
        Surface(color = KhepriTheme.colors.background, contentColor = KhepriTheme.colors.foreground, content = form)
    }

    @Test
    @Config(qualifiers = "w360dp-h480dp-xhdpi")
    fun `last night`() {
        var night by mutableStateOf(SleepUiState())
        showForm { SleepContent(night, onEvent = {}) }
        shots.capture("sleep")
        // Logged elsewhere, off the grid and without a quality.
        night = SleepUiState(total = 452, quality = null, error = offline)
        shots.capture("sleep_logged_failed")
    }

    @Test
    @Config(qualifiers = "w360dp-h1100dp-xhdpi")
    fun `last night in large Portuguese text`() {
        showForm { SleepContent(SleepUiState(), onEvent = {}) }
        large("sleep_2x_pt_pt")
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun `a new habit`() {
        var habit by mutableStateOf(HabitUiState("Stretch 10 minutes", days = setOf(DayOfWeek.MONDAY)))
        showForm { HabitContent(habit, onEvent = {}) }
        everyVariant("habit")
        habit = HabitUiState(choosingArea = true)
        shots.captureScreen("habit_area")
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun `a new reminder`() {
        var reminder by mutableStateOf(ReminderUiState("Protein after training"))
        showForm { ReminderContent(reminder, onEvent = {}) }
        everyVariant("reminder")
        reminder = reminder.copy(pickingTime = true)
        shots.captureScreen("reminder_time")
    }
}
