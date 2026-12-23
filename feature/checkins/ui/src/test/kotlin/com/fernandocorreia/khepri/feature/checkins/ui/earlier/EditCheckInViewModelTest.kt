package com.fernandocorreia.khepri.feature.checkins.ui.earlier

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.core.ui.ActionState
import com.fernandocorreia.khepri.feature.checkins.domain.model.GoalOption
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.LoadCheckInGoals
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.LoadCheckIns
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.UpdateCheckIn
import com.fernandocorreia.khepri.feature.checkins.ui.FakeCheckInRepository
import com.fernandocorreia.khepri.feature.checkins.ui.FakeNavigator
import com.fernandocorreia.khepri.feature.checkins.ui.earlier
import com.fernandocorreia.khepri.feature.checkins.ui.goals
import com.fernandocorreia.khepri.feature.checkins.ui.today.CheckInDraft
import com.fernandocorreia.khepri.feature.checkins.ui.today.CheckInEvent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class EditCheckInViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val repository = FakeCheckInRepository().also { it.earlier = earlier }
    private val navigator = FakeNavigator()
    private val bus = FakeDataChangeBus()
    private val saved = SavedStateHandle()
    private val route = Sheet.EditCheckIn("c0")
    private val network = AppError.Network(interrupted = false)

    private fun open(handle: SavedStateHandle = saved) =
        EditCheckInViewModel(
                route,
                LoadCheckIns(repository),
                LoadCheckInGoals(repository),
                UpdateCheckIn(repository, bus, immediateAccountWrites()),
                navigator,
                handle,
            )
            .also { settle() }

    private fun settle() = main.dispatcher.scheduler.runCurrent()

    private fun EditCheckInViewModel.form(vararg events: CheckInEvent.Form) {
        events.forEach { onEvent(EditCheckInEvent.Form(it)) }
        settle()
    }

    @Test
    fun `an earlier day is saved under its own id, once, and closes the sheet`() {
        val model = open()
        assertEquals(CheckInDraft.of(earlier.first()), model.state.value.draft)
        repository.earlierGate = CompletableDeferred()
        model.form(CheckInEvent.MoodChanged(5), CheckInEvent.Save, CheckInEvent.Save, CheckInEvent.MoodChanged(1))
        assertEquals(ActionState.Running, model.state.value.save)
        repository.earlierGate?.complete(Unit)
        settle()
        assertEquals(listOf("c0" to CheckInDraft.of(earlier.first()).copy(mood = 5).toForm()), repository.updates)
        assertEquals(listOf(DataScope.Day), bus.emitted)
        assertEquals(listOf<Route>(route), navigator.closed)
    }

    @Test
    fun `an edit of a day that is gone keeps what was typed`() {
        val gone = AppError.NotFound("That check-in is gone.")
        repository.refusal = gone
        val model = open()
        model.form(CheckInEvent.WinsChanged("Slept well."), CheckInEvent.Save)
        assertEquals(ActionState.Failed(gone), model.state.value.save)
        assertEquals("Slept well.", model.state.value.draft.wins)
        assertEquals(listOf(DataScope.Day), bus.emitted)
        assertEquals(emptyList<Route>(), navigator.closed)
    }

    @Test
    fun `a goal the server no longer takes is said on the form, and none is taken`() {
        repository.earlier = listOf(earlier.first().copy(relatedGoalId = "old", relatedGoalTitle = "Swim a mile"))
        val refused = AppError.FieldValidation("Check the form", mapOf("related_goal_id" to "Not available."))
        repository.refusal = refused
        val model = open()
        model.form(CheckInEvent.Save)
        assertEquals(ActionState.Failed(refused), model.state.value.save)
        repository.refusal = null
        model.form(CheckInEvent.GoalChanged(null), CheckInEvent.Save)
        assertEquals(listOf("old", null), repository.updates.map { it.second.relatedGoalId })
        assertEquals(listOf<Route>(route), navigator.closed)
    }

    @Test
    fun `what was typed comes back after process death`() {
        open().form(CheckInEvent.NotesChanged("Travel day."), CheckInEvent.GoalChanged(null))
        val again = open(SavedStateHandle(saved.keys().associateWith { saved.get<Any?>(it) }))
        assertEquals(
            CheckInDraft.of(earlier.first()).copy(notes = "Travel day.", goalId = null),
            again.state.value.draft,
        )
    }

    @Test
    fun `a day that could not be read can be asked for again, and one not listed closes the sheet`() {
        repository.todayResult = Outcome.Err(network)
        val model = open()
        assertEquals(network, model.state.value.unread)
        assertNull(model.state.value.checkIn)
        model.form(CheckInEvent.Save)
        assertEquals(0, repository.updates.size)
        repository.todayResult = Outcome.Ok(null)
        model.onEvent(EditCheckInEvent.Retry)
        settle()
        assertEquals(earlier.first(), model.state.value.checkIn)
        repository.earlier = emptyList()
        open()
        assertEquals(listOf<Route>(route), navigator.closed)
    }

    @Test
    fun `a goal that is no longer active still reads, also when the goals do not load`() {
        val old = GoalOption("old", "Swim a mile")
        repository.earlier = listOf(earlier.first().copy(relatedGoalId = old.id, relatedGoalTitle = old.title))
        assertEquals(goals + old, open().state.value.goals)
        repository.goalsResult = Outcome.Err(network)
        assertEquals(listOf(old), open().state.value.goals)
    }
}
