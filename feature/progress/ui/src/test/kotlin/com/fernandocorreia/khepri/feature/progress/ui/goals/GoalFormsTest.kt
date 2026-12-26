package com.fernandocorreia.khepri.feature.progress.ui.goals

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.progress.domain.model.GOAL_CATEGORIES
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalChange
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalDraft
import com.fernandocorreia.khepri.feature.progress.domain.usecase.ChangeGoal
import com.fernandocorreia.khepri.feature.progress.domain.usecase.SaveGoal
import com.fernandocorreia.khepri.feature.progress.ui.goals.form.DayEvent
import com.fernandocorreia.khepri.feature.progress.ui.goals.form.GoalFormEvent
import com.fernandocorreia.khepri.feature.progress.ui.goals.form.GoalFormViewModel
import com.fernandocorreia.khepri.feature.progress.ui.goals.form.GoalNoteEvent
import com.fernandocorreia.khepri.feature.progress.ui.goals.form.GoalNoteViewModel
import com.fernandocorreia.khepri.feature.progress.ui.goals.form.MilestoneEvent
import com.fernandocorreia.khepri.feature.progress.ui.goals.form.MilestoneViewModel
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GoalFormsTest : GoalModelTest() {
    private val saved = SavedStateHandle()
    private val december = LocalDate.of(2026, 12, 6)
    private val changeGoal = ChangeGoal(repository, bus, immediateAccountWrites())

    private fun form(route: Sheet.GoalForm = Sheet.GoalForm()) =
        GoalFormViewModel(route, SaveGoal(repository, bus, immediateAccountWrites()), navigator, clock, saved)

    private fun note() = GoalNoteViewModel(Sheet.GoalNote("half"), changeGoal, navigator, saved)

    private fun milestone(due: String?) =
        MilestoneViewModel(
            Sheet.EditMilestone("half", "sixteen", "Run 16 km", due),
            changeGoal,
            navigator,
            clock,
            saved,
        )

    @Test
    fun `a goal needs a name, and one without a deadline sends none`() {
        val model = form()
        model.onEvent(GoalFormEvent.Title("  "))
        assertFalse(model.state.value.save.canSave)
        model.onEvent(GoalFormEvent.Title("Read more"))
        assertTrue(model.state.value.save.canSave)
        model.onEvent(GoalFormEvent.Save)
        settle()
        assertEquals(listOf<Any>(GoalDraft("Read more")), repository.sent)
        assertEquals(listOf<Route>(Sheet.GoalForm()), navigator.closed)
    }

    @Test
    fun `a deadline starts three months from today here, and today in UTC is the first the server takes`() {
        val model = form()
        model.onEvent(GoalFormEvent.Title("Read more"))
        model.onEvent(GoalFormEvent.Deadline(DayEvent.Switch(on = true)))
        assertEquals(LocalDate.of(2027, 1, 14), model.state.value.deadline.chosen)
        assertEquals(LocalDate.of(2026, 10, 15), model.state.value.earliest)
        model.onEvent(GoalFormEvent.Deadline(DayEvent.Open))
        model.onEvent(GoalFormEvent.Deadline(DayEvent.Pick(december)))
        assertFalse(model.state.value.deadline.isPicking)
        model.onEvent(GoalFormEvent.Save)
        settle()
        assertEquals(listOf<Any>(GoalDraft("Read more", due = december)), repository.sent)
    }

    @Test
    fun `a goal whose deadline has passed keeps its form with the server's reason`() {
        val past = Sheet.GoalForm("half", "Run", category = "fitness", due = "2026-09-01")
        val model = form(past)
        repository.refusal = refused
        model.onEvent(GoalFormEvent.Title("Run far"))
        model.onEvent(GoalFormEvent.Save)
        settle()
        assertEquals(refused, model.state.value.save.error)
        assertEquals("Run far", model.state.value.title)
        assertEquals(emptyList<Route>(), navigator.closed)
        repository.refusal = null
        model.onEvent(GoalFormEvent.Deadline(DayEvent.Switch(on = false)))
        model.onEvent(GoalFormEvent.Save)
        settle()
        assertEquals("half" to GoalDraft("Run far", category = "fitness"), repository.sent.last())
        assertEquals(listOf<Route>(past), navigator.closed)
    }

    @Test
    fun `an area this build does not know is kept and can be left`() {
        val model = form(Sheet.GoalForm("lisbon", "Garden", category = "garden"))
        assertEquals(GOAL_CATEGORIES + "garden", model.state.value.categories)
        repository.refusal = offline
        model.onEvent(GoalFormEvent.Save)
        settle()
        assertEquals("lisbon" to GoalDraft("Garden", category = "garden"), repository.sent.single())
        model.onEvent(GoalFormEvent.Area("health"))
        assertEquals(GOAL_CATEGORIES, model.state.value.categories)
    }

    @Test
    fun `a form comes back after process death, and a save in flight takes no more changes`() {
        form().run {
            onEvent(GoalFormEvent.Title("Read more"))
            onEvent(GoalFormEvent.Motivation("Sleep"))
            onEvent(GoalFormEvent.Success("A book a month"))
            onEvent(GoalFormEvent.Area("learning"))
            onEvent(GoalFormEvent.Deadline(DayEvent.Switch(on = true)))
            onEvent(GoalFormEvent.Deadline(DayEvent.Pick(december)))
        }
        val model = form()
        repository.gate = CompletableDeferred()
        model.onEvent(GoalFormEvent.Save)
        model.onEvent(GoalFormEvent.Title("Something else"))
        model.onEvent(GoalFormEvent.Save)
        settle()
        assertTrue(model.state.value.saving)
        assertEquals(
            listOf<Any>(GoalDraft("Read more", "Sleep", "A book a month", "learning", december)),
            repository.sent,
        )
    }

    @Test
    fun `a note says how far along only when asked to`() {
        val model = note()
        assertFalse(model.state.value.save.canSave)
        model.onEvent(GoalNoteEvent.Text("Ran 12 km"))
        model.onEvent(GoalNoteEvent.SayProgress(on = true))
        model.onEvent(GoalNoteEvent.Progress(40))
        repository.refusal = offline
        model.onEvent(GoalNoteEvent.Save)
        settle()
        assertEquals(offline, model.state.value.save.error)
        repository.refusal = null
        val back = note()
        assertEquals(40, back.state.value.progress)
        back.onEvent(GoalNoteEvent.SayProgress(on = false))
        back.onEvent(GoalNoteEvent.Save)
        settle()
        assertEquals(
            listOf<Any>(GoalChange.AddNote("Ran 12 km", 40), GoalChange.AddNote("Ran 12 km", null)),
            repository.sent,
        )
        assertEquals(listOf<Route>(Sheet.GoalNote("half")), navigator.closed)
    }

    @Test
    fun `a milestone's day can be taken away, and one without starts today here`() {
        val dated = milestone("2026-11-01")
        dated.onEvent(MilestoneEvent.Day(DayEvent.Switch(on = false)))
        dated.onEvent(MilestoneEvent.Save)
        settle()
        assertEquals(listOf<Any>(GoalChange.EditMilestone("sixteen", "Run 16 km", null)), repository.sent)
        saved.keys().forEach { saved.remove<Any>(it) }
        val bare = milestone(due = null)
        assertNull(bare.state.value.day.chosen)
        bare.onEvent(MilestoneEvent.Day(DayEvent.Switch(on = true)))
        assertEquals(LocalDate.of(2026, 10, 14), bare.state.value.day.chosen)
    }
}
