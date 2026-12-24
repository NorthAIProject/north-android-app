package com.fernandocorreia.khepri.feature.wellbeing.ui.care.sheets

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.CareChange
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.HabitArea
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Night
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.ChangeCare
import com.fernandocorreia.khepri.feature.wellbeing.ui.FakeCare
import com.fernandocorreia.khepri.feature.wellbeing.ui.ModelTest
import java.time.DayOfWeek
import java.time.LocalTime
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CareSheetsViewModelTest : ModelTest() {
    private val repository = FakeCare()
    private val saved = SavedStateHandle()
    private val change = ChangeCare(repository, bus, immediateAccountWrites())

    private fun sleep(route: Sheet.LogSleep) = SleepViewModel(route, change, navigator, clock, saved)

    private fun habit() = HabitViewModel(change, navigator, saved)

    private fun reminder() = ReminderViewModel(change, navigator, saved)

    @Test
    fun `changing a night sends back what the form does not show`() {
        val route = Sheet.LogSleep(450, quality = null, "23:10", "06:45", "Hot", readOn = "2026-10-14")
        val model = sleep(route)
        model.onEvent(SleepEvent.Quality(5))
        model.onEvent(SleepEvent.Save)
        advance()
        assertEquals(
            listOf<CareChange>(CareChange.LogNight(Night(450, 5, "23:10", "06:45", "Hot"))),
            repository.changes,
        )
        assertEquals(listOf<Route>(route), navigator.closed)
    }

    @Test
    fun `a sheet of an earlier day is about a new night`() {
        val route = Sheet.LogSleep(450, quality = 2, "23:10", "06:45", "Hot", readOn = "2026-10-13")
        saved["sleep-total"] = 300
        val model = sleep(route)
        assertEquals(SleepUiState(), model.state.value)
        model.onEvent(SleepEvent.Save)
        advance()
        assertEquals(
            listOf<CareChange>(CareChange.LogNight(Night(SleepUiState.NEW_NIGHT, quality = 3))),
            repository.changes,
        )
    }

    @Test
    fun `a night off the grid keeps its length`() {
        listOf(452, 18 * 60, 24 * 60).forEach { minutes ->
            val model = SleepViewModel(Sheet.LogSleep(minutes), change, navigator, clock, SavedStateHandle())
            assertEquals(null, model.state.value.quality)
            model.onEvent(SleepEvent.Save)
            advance()
            assertEquals(CareChange.LogNight(Night(minutes)), repository.changes.last())
        }
    }

    @Test
    fun `a step from a length off the grid lands on it`() {
        val night = SleepUiState(total = 452)
        assertEquals(455, night.withMinutes(37).total)
        assertEquals(450, night.withMinutes(27).total)
        assertEquals(512, night.withHours(8).total)
        // Past the last step there is only down.
        assertEquals(475, SleepUiState(total = 478).withMinutes(53).total)
        assertEquals(18, SleepUiState.of(Sheet.LogSleep(18 * 60)).maxHours)
        assertEquals(16, SleepUiState.of(Sheet.LogSleep(60)).maxHours)
    }

    @Test
    fun `a new night starts at 7 h 30 and quality 3, and none is no night`() {
        val model = sleep(Sheet.LogSleep())
        model.onEvent(SleepEvent.Hours(0))
        model.onEvent(SleepEvent.Minutes(0))
        assertFalse(model.state.value.save.canSave)
        model.onEvent(SleepEvent.Save)
        advance()
        assertEquals(emptyList<CareChange>(), repository.changes)
        SleepViewModel(Sheet.LogSleep(), change, navigator, clock, SavedStateHandle()).onEvent(SleepEvent.Save)
        advance()
        assertEquals(listOf<CareChange>(CareChange.LogNight(Night(450, quality = 3))), repository.changes)
    }

    @Test
    fun `a refused habit stays typed`() {
        val refusal = AppError.FieldValidation("Name is too long.", emptyMap())
        repository.refusal = refusal
        val model = habit()
        model.onEvent(HabitEvent.Name("Stretch "))
        model.onEvent(HabitEvent.Area(HabitArea.Fitness))
        model.onEvent(HabitEvent.Day(DayOfWeek.SUNDAY))
        model.onEvent(HabitEvent.Save)
        advance()
        assertEquals("Stretch ", model.state.value.name)
        assertEquals(refusal, model.state.value.error)
        assertEquals(emptyList<Route>(), navigator.closed)
        repository.refusal = null
        model.onEvent(HabitEvent.Save)
        advance()
        val weekdays = setOf(1, 2, 3, 4, 5, 6)
        assertEquals(CareChange.AddHabit("Stretch", HabitArea.Fitness, weekdays), repository.changes.last())
        assertEquals(listOf<Route>(Sheet.NewHabit), navigator.closed)
    }

    @Test
    fun `a habit needs a name and a day`() {
        val model = habit()
        assertFalse(model.state.value.save.canSave)
        model.onEvent(HabitEvent.Name("Stretch"))
        assertTrue(model.state.value.save.canSave)
        DayOfWeek.entries.forEach { model.onEvent(HabitEvent.Day(it)) }
        assertFalse(model.state.value.save.canSave)
    }

    @Test
    fun `a reminder needs a name and a day, and starts at 19 00`() {
        val model = reminder()
        assertFalse(model.state.value.save.canSave)
        model.onEvent(ReminderEvent.Label("Protein "))
        DayOfWeek.entries.forEach { model.onEvent(ReminderEvent.Day(it)) }
        assertFalse(model.state.value.save.canSave)
        model.onEvent(ReminderEvent.Day(DayOfWeek.SUNDAY))
        model.onEvent(ReminderEvent.Save)
        advance()
        val asked = CareChange.AddReminder("Protein", LocalTime.of(19, 0), setOf(0))
        assertEquals(listOf<CareChange>(asked), repository.changes)
        assertEquals(listOf<Route>(Sheet.NewReminder), navigator.closed)
    }

    @Test
    fun `what was typed comes back after process death`() {
        sleep(Sheet.LogSleep(452, quality = 2)).run {
            onEvent(SleepEvent.Hours(6))
            onEvent(SleepEvent.Quality(1))
            assertEquals(state.value, sleep(Sheet.LogSleep(452, quality = 2)).state.value)
        }
        habit().run {
            onEvent(HabitEvent.Name("Read"))
            onEvent(HabitEvent.Area(HabitArea.Learning))
            onEvent(HabitEvent.Day(DayOfWeek.MONDAY))
            assertEquals(state.value, habit().state.value)
        }
        reminder().run {
            onEvent(ReminderEvent.Label("Tea"))
            onEvent(ReminderEvent.Time(LocalTime.of(7, 5)))
            onEvent(ReminderEvent.Day(DayOfWeek.MONDAY))
            assertEquals(state.value, reminder().state.value)
        }
    }
}
