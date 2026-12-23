package com.fernandocorreia.khepri.feature.training.ui.prescription

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.training.domain.model.PlanEdit
import com.fernandocorreia.khepri.feature.training.domain.model.PlanExercise
import com.fernandocorreia.khepri.feature.training.domain.usecase.EditPlan
import com.fernandocorreia.khepri.feature.training.domain.usecase.ObserveTraining
import com.fernandocorreia.khepri.feature.training.ui.FakeNavigator
import com.fernandocorreia.khepri.feature.training.ui.FakeTrainingRepository
import com.fernandocorreia.khepri.feature.training.ui.strength
import com.fernandocorreia.khepri.feature.training.ui.training
import java.time.Instant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class PrescriptionViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension()

    private val repository = FakeTrainingRepository()
    private val navigator = FakeNavigator()
    private val saved = SavedStateHandle()

    private fun open(exercise: PlanExercise, index: Int = 0): PrescriptionViewModel {
        val day = strength.days[0].copy(exercises = listOf(exercise))
        repository.training.value = Cached(training.copy(plan = strength.copy(days = listOf(day))), Instant.EPOCH)
        return PrescriptionViewModel(
            Sheet.Prescription("plan-1", 0, index),
            ObserveTraining(repository),
            EditPlan(repository, immediateAccountWrites(), FakeDataChangeBus()),
            navigator,
            saved,
        )
    }

    @Test
    fun `it opens on the plan as written, and saves what was changed`() {
        val model = open(PlanExercise("Squat", sets = 4, reps = "8-12", restSeconds = 90, setsThisWeek = 2))
        assertEquals(PrescriptionUiState("Squat", 4, "8-12", 90, isLoaded = true), model.state.value)
        model.onEvent(PrescriptionEvent.Sets(5))
        model.onEvent(PrescriptionEvent.Reps(" AMRAP "))
        model.onEvent(PrescriptionEvent.Rest(105))
        model.onEvent(PrescriptionEvent.Save)
        assertEquals(listOf("plan-1" to PlanEdit.Prescribe(0, 0, 5, "AMRAP", 105)), repository.edits)
        assertEquals(1, navigator.closed.size)
    }

    @Test
    fun `an imported exercise that states nothing starts at one set and cannot be saved without reps`() {
        val model = open(PlanExercise("Squat", sets = 0, reps = "", restSeconds = 0))
        assertEquals(1, model.state.value.sets)
        assertFalse(model.state.value.canSave)
        model.onEvent(PrescriptionEvent.Save)
        assertTrue(repository.edits.isEmpty())
    }

    @Test
    fun `what was typed comes back after process death, and an exercise that is gone closes the sheet`() {
        val squat = PlanExercise("Squat", sets = 4, reps = "8-12", restSeconds = 90)
        open(squat).onEvent(PrescriptionEvent.Reps("5"))
        assertEquals("5", open(squat).state.value.reps)
        open(squat, index = 3)
        assertEquals(listOf<Route>(Sheet.Prescription("plan-1", 0, 3)), navigator.closed)
    }
}
