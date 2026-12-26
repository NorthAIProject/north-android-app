package com.fernandocorreia.khepri.feature.progress.ui.goals

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalChange
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalDetail
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalStatus
import com.fernandocorreia.khepri.feature.progress.domain.usecase.ChangeGoal
import com.fernandocorreia.khepri.feature.progress.domain.usecase.DeleteGoal
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadGoal
import com.fernandocorreia.khepri.feature.progress.ui.goals.detail.GoalEvent
import com.fernandocorreia.khepri.feature.progress.ui.goals.detail.GoalOverlay
import com.fernandocorreia.khepri.feature.progress.ui.goals.detail.GoalPart
import com.fernandocorreia.khepri.feature.progress.ui.goals.detail.GoalRefusal
import com.fernandocorreia.khepri.feature.progress.ui.goals.detail.GoalUiState
import com.fernandocorreia.khepri.feature.progress.ui.goals.detail.GoalViewModel
import com.fernandocorreia.khepri.feature.progress.ui.goals.detail.previewGoal
import kotlinx.coroutines.CompletableDeferred
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class GoalViewModelTest : GoalModelTest() {
    private val saved = SavedStateHandle()
    private val route = Route.Goal("half")
    private val model by lazy { build() }

    private fun build() =
        GoalViewModel(
            route,
            LoadGoal(repository),
            ChangeGoal(repository, bus, immediateAccountWrites()),
            DeleteGoal(repository, bus, immediateAccountWrites()),
            navigator,
            clock,
            bus,
            saved,
        )

    private val state
        get() = model.state.value

    private val shown: GoalDetail
        get() = (state.page.content as Loadable.Content).value

    private fun send(vararg events: GoalEvent) {
        events.forEach(model::onEvent)
        settle()
    }

    @Test
    fun `a double tap marks a milestone once, and its row waits for the server`() {
        watch(model.state)
        repository.gate = CompletableDeferred()
        send(GoalEvent.Mark("sixteen", done = true), GoalEvent.Mark("sixteen", done = true))
        assertEquals(setOf("sixteen"), state.pending)
        assertEquals(false, shown.milestones.last().done)
        repository.gate?.complete(Unit)
        settle()
        assertEquals(listOf<Any>(GoalChange.MarkMilestone("sixteen", done = true)), repository.sent)
        assertEquals(true, shown.milestones.last().done)
        assertEquals(emptySet<String>(), state.pending)
        assertEquals(listOf(DataScope.Goals), bus.emitted)
    }

    @Test
    fun `a new milestone refused stays in its field with the reason`() {
        watch(model.state)
        repository.refusal = offline
        send(GoalEvent.Type("Run 21 km"), GoalEvent.AddMilestone)
        assertEquals("Run 21 km", state.milestone)
        assertEquals(GoalRefusal(GoalPart.Milestones, offline), state.refusal)
        repository.refusal = null
        send(GoalEvent.AddMilestone)
        assertEquals("", state.milestone)
        assertNull(state.refusal)
        assertEquals(List(2) { GoalChange.AddMilestone("Run 21 km") }, repository.sent)
    }

    @Test
    fun `what is typed while a milestone is added stays, and comes back after process death`() {
        watch(model.state)
        repository.gate = CompletableDeferred()
        send(GoalEvent.Type("Run 21 km"), GoalEvent.AddMilestone, GoalEvent.Type("Buy shoes"))
        repository.gate?.complete(Unit)
        settle()
        assertEquals("Buy shoes", state.milestone)
        assertEquals("Buy shoes", build().state.value.milestone)
    }

    @Test
    fun `a blank milestone is not sent`() {
        watch(model.state)
        send(GoalEvent.Type("  "), GoalEvent.AddMilestone)
        assertEquals(emptyList<Any>(), repository.sent)
    }

    @Test
    fun `a read that began before a status change does not undo it`() {
        watch(model.state)
        val before = CompletableDeferred<Unit>()
        val after = CompletableDeferred<Unit>()
        repository.readGate = before
        send(GoalEvent.Refresh)
        repository.readGate = after
        send(GoalEvent.Show(GoalOverlay.Status), GoalEvent.PickStatus(GoalStatus.Paused))
        assertNull(state.overlay)
        before.complete(Unit)
        settle()
        assertEquals(setOf(GoalUiState.GOAL), state.pending)
        after.complete(Unit)
        settle()
        assertEquals(GoalStatus.Paused, shown.goal.status)
        assertEquals(emptySet<String>(), state.pending)
    }

    @Test
    fun `a change asks for the goal once`() {
        watch(model.state)
        assertEquals(1, repository.reads)
        send(GoalEvent.Mark("sixteen", done = true))
        assertEquals(2, repository.reads)
        assertEquals(emptySet<String>(), state.pending)
    }

    @Test
    fun `two milestones marked at once both wait until a read has them`() {
        watch(model.state)
        val gate = CompletableDeferred<Unit>()
        repository.readGate = gate
        send(GoalEvent.Mark("sixteen", done = true), GoalEvent.Mark("ten", done = false))
        assertEquals(setOf("sixteen", "ten"), state.pending)
        gate.complete(Unit)
        settle()
        assertEquals(listOf(false, true), shown.milestones.map { it.done })
        assertEquals(emptySet<String>(), state.pending)
    }

    @Test
    fun `the status it has is not sent again`() {
        watch(model.state)
        send(GoalEvent.PickStatus(GoalStatus.Active))
        assertEquals(emptyList<Any>(), repository.sent)
    }

    @Test
    fun `a change made but not read back is not a failure`() {
        watch(model.state)
        repository.unread = offline
        send(GoalEvent.Type("Run 21 km"), GoalEvent.AddMilestone)
        assertEquals("", state.milestone)
        assertNull(state.refusal)
        assertEquals(previewGoal, shown)
        assertEquals(emptySet<String>(), state.pending)
    }

    @Test
    fun `a milestone gone already is a removal done, and the page is read again`() {
        watch(model.state)
        repository.refusal = AppError.NotFound(null)
        repository.detail = previewGoal.copy(milestones = previewGoal.milestones.take(1))
        send(GoalEvent.DeleteMilestone("sixteen"))
        assertNull(state.refusal)
        assertEquals(1, shown.milestones.size)
    }

    @Test
    fun `a deleted goal closes its page, which never says that it is missing`() {
        watch(model.state)
        send(GoalEvent.Show(GoalOverlay.Delete), GoalEvent.Delete)
        assertEquals(listOf<Any>("delete half"), repository.sent)
        assertEquals(listOf<Route>(route), navigator.closed)
        assertEquals(PageState(Loadable.Content(previewGoal)), state.page)
    }

    @Test
    fun `a goal that could not be deleted stays with the reason`() {
        watch(model.state)
        repository.refusal = offline
        send(GoalEvent.Delete)
        assertEquals(emptyList<Route>(), navigator.closed)
        assertEquals(GoalRefusal(GoalPart.Goal, offline), state.refusal)
        assertEquals(emptySet<String>(), state.pending)
        repository.refusal = null
        send(GoalEvent.Delete)
        assertEquals(listOf<Route>(route), navigator.closed)
    }

    @Test
    fun `a goal deleted elsewhere is not kept on its open page`() {
        watch(model.state)
        repository.unread = AppError.NotFound(null)
        send(GoalEvent.Refresh)
        assertEquals(Loadable.Failed(AppError.NotFound(null)), state.page.content)
    }

    @Test
    fun `the forms open on what the page shows`() {
        watch(model.state)
        send(GoalEvent.Show(GoalOverlay.Options), GoalEvent.Edit)
        send(GoalEvent.AddNote, GoalEvent.EditMilestone(previewGoal.milestones.last()))
        assertEquals(
            listOf(
                Sheet.GoalForm(
                    "half",
                    "Run a half marathon",
                    "Prove I can keep a plan for three months.",
                    "Finish under 2:10.",
                    "fitness",
                    "2026-12-06",
                ),
                Sheet.GoalNote("half"),
                Sheet.EditMilestone("half", "sixteen", "Run 16 km", "2026-11-01"),
            ),
            navigator.pushed,
        )
        assertNull(state.overlay)
    }
}
