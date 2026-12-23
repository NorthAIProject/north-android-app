package com.fernandocorreia.khepri.feature.training.ui.intake

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.training.domain.model.TrainingIntake
import com.fernandocorreia.khepri.feature.training.domain.usecase.CreatePlan
import com.fernandocorreia.khepri.feature.training.domain.usecase.LoadIntake
import com.fernandocorreia.khepri.feature.training.ui.FakeIntakeRepository
import com.fernandocorreia.khepri.feature.training.ui.FakeNavigator
import com.fernandocorreia.khepri.feature.training.ui.NoGrace
import kotlinx.coroutines.CompletableDeferred
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class IntakeViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension()

    private val repository = FakeIntakeRepository()
    private val navigator = FakeNavigator()
    private val saved = SavedStateHandle()
    private val last =
        TrainingIntake(
            goal = "Run a 10k",
            experience = "returning",
            daysPerWeek = 4,
            sessionMinutes = 60,
            equipment = setOf("dumbbell", "sandbag"),
            limitations = "Left knee",
            weekdays = setOf("Tuesday"),
        )

    private fun open() =
        IntakeViewModel(
            LoadIntake(repository),
            CreatePlan(repository, immediateAccountWrites(), NoGrace, FakeDataChangeBus()),
            navigator,
            saved,
        )

    @Test
    fun `it starts with the last plan's answers, all but the ones given before they came`() {
        repository.last = Outcome.Ok(last)
        val gate = CompletableDeferred<Unit>()
        repository.gate = gate
        val model = open()
        model.onEvent(IntakeEvent.Goal("Get stronger"))
        model.onEvent(IntakeEvent.Equipment("barbell", isOn = true))
        gate.complete(Unit)
        assertEquals(last.copy(goal = "Get stronger", equipment = setOf("barbell")), model.state.value.form)
    }

    @Test
    fun `with no last answers the form starts from its own`() {
        repository.last = Outcome.Err(AppError.Network(interrupted = false))
        val state = open().state.value
        assertEquals(TrainingIntake("", "beginner", daysPerWeek = 3, sessionMinutes = 45), state.form)
        assertFalse(state.canCreate)
        assertEquals(null, state.error)
    }

    @Test
    fun `the days picked set how many, and none gives the number back`() {
        val model = open()
        model.onEvent(IntakeEvent.Days(5))
        listOf("Friday", "Monday").forEach { model.onEvent(IntakeEvent.Weekday(it)) }
        assertEquals(2, model.state.value.trainingDays)
        model.onEvent(IntakeEvent.Goal("Lift"))
        model.onEvent(IntakeEvent.Create)
        assertEquals(2, repository.created.single().daysPerWeek)
        assertEquals(setOf("Friday", "Monday"), repository.created.single().weekdays)
        assertEquals(listOf<Route>(Sheet.NewPlan), navigator.closed)
        listOf("Friday", "Monday").forEach { open().onEvent(IntakeEvent.Weekday(it)) }
        assertEquals(5, open().state.value.trainingDays)
    }

    @Test
    fun `a plan that failed keeps the form and says why`() {
        repository.answer = Outcome.Err(AppError.Network(interrupted = false))
        val model = open()
        model.onEvent(IntakeEvent.Create)
        assertTrue(repository.created.isEmpty())
        model.onEvent(IntakeEvent.Goal("Lift"))
        model.onEvent(IntakeEvent.Create)
        assertEquals("Lift", model.state.value.form.goal)
        assertEquals(AppError.Network(interrupted = false), model.state.value.error)
        assertTrue(model.state.value.canCreate)
        assertTrue(navigator.closed.isEmpty())
    }

    @Test
    fun `the form comes back after process death, and is not filled in again`() {
        repository.last = Outcome.Ok(last)
        open().run {
            onEvent(IntakeEvent.Goal(""))
            onEvent(IntakeEvent.Minutes(30))
            onEvent(IntakeEvent.Experience("advanced"))
            onEvent(IntakeEvent.Limitations(""))
        }
        val form = open().state.value.form
        assertEquals(last.copy(goal = "", sessionMinutes = 30, experience = "advanced", limitations = ""), form)
        assertEquals(1, repository.reads)
    }
}
