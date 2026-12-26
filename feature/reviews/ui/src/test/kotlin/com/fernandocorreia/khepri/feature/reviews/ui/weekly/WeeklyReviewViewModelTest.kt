package com.fernandocorreia.khepri.feature.reviews.ui.weekly

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.reviews.domain.model.RankedGoal
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeekDraft
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeekFocus
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeekVolume
import com.fernandocorreia.khepri.feature.reviews.domain.usecase.LoadWeeklyReview
import com.fernandocorreia.khepri.feature.reviews.domain.usecase.SaveWeek
import com.fernandocorreia.khepri.feature.reviews.ui.ReviewsModelTest
import kotlinx.coroutines.CompletableDeferred
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WeeklyReviewViewModelTest : ReviewsModelTest() {
    private val repository = FakeWeeks()
    private val handle = SavedStateHandle()
    private val model by lazy { model() }

    private fun model() =
        WeeklyReviewViewModel(
            LoadWeeklyReview(repository),
            SaveWeek(repository, bus, writes),
            navigator,
            clock,
            handle,
        )

    private val state
        get() = model.state.value

    private fun send(vararg events: WeeklyReviewEvent) {
        events.forEach { model.onEvent(it) }
        settle()
    }

    @Test
    fun `the steps go forward and back, and Back leaves from the first`() {
        watch(model.state)
        repeat(4) { send(WeeklyReviewEvent.Next) }
        assertEquals(WeekStep.Training, state.step)
        repeat(3) { send(WeeklyReviewEvent.Back) }
        assertEquals(WeekStep.Week, state.step)
        assertEquals(emptyList<Route>(), navigator.closed)
        send(WeeklyReviewEvent.Back)
        assertEquals(listOf<Route>(Sheet.WeeklyReview), navigator.closed)
    }

    @Test
    fun `what is chosen is saved, and the goals and the plan reload`() {
        watch(model.state)
        assertFalse(state.isHeld)
        send(
            WeeklyReviewEvent.Prioritize(0, "Three runs"),
            WeeklyReviewEvent.Move("read", 0),
            WeeklyReviewEvent.PickVolume(WeekVolume.Deload),
        )
        assertTrue(state.isHeld)
        assertEquals(listOf("read", "run", "deck"), state.goals.map { it.id })
        send(WeeklyReviewEvent.Save)
        assertEquals(
            listOf(
                WeekDraft(
                    previewWeeklyReview.planning,
                    listOf("Three runs", "", ""),
                    listOf("read", "run", "deck"),
                    WeekVolume.Deload,
                )
            ),
            repository.saved,
        )
        assertEquals(listOf(DataScope.Goals, DataScope.Training), bus.emitted)
        assertTrue(state.isDone)
        assertFalse(state.isHeld)
    }

    @Test
    fun `changed after it was saved, it can be saved again`() {
        watch(model.state)
        send(WeeklyReviewEvent.Save, WeeklyReviewEvent.PickVolume(WeekVolume.Build))
        // Nothing changes while it is being saved.
        assertEquals(WeekVolume.Hold, state.draft?.volume)
        send(WeeklyReviewEvent.PickVolume(WeekVolume.Build))
        assertFalse(state.isDone)
        assertTrue(state.isHeld)
        send(WeeklyReviewEvent.PickVolume(WeekVolume.Hold))
        assertTrue(state.isDone)
    }

    @Test
    fun `a goal moves one place either way, and no further than the ends`() {
        watch(model.state)
        send(WeeklyReviewEvent.Move("run", 1))
        assertEquals(listOf("deck", "run", "read"), state.draft?.goalOrder)
        send(WeeklyReviewEvent.Move("run", 9))
        assertEquals(listOf("deck", "read", "run"), state.draft?.goalOrder)
        send(WeeklyReviewEvent.Move("run", -1))
        assertEquals(listOf("run", "deck", "read"), state.draft?.goalOrder)
    }

    @Test
    fun `a priority is no longer than the server takes`() {
        watch(model.state)
        send(WeeklyReviewEvent.Prioritize(1, "x".repeat(200)))
        assertEquals(120, state.draft?.priorities?.get(1)?.length)
        // An emoji is one of them and is not cut in two.
        send(WeeklyReviewEvent.Prioritize(1, "x".repeat(119) + "🏃🏃"))
        assertEquals("x".repeat(119) + "🏃", state.draft?.priorities?.get(1))
    }

    @Test
    fun `a refused save keeps what was chosen, over the goals as they are now`() {
        watch(model.state)
        send(WeeklyReviewEvent.Prioritize(0, "Three runs"), WeeklyReviewEvent.Move("read", 0))
        repository.refusal = AppError.FieldValidation("That order does not match your active goals.", emptyMap())
        repository.review =
            previewWeeklyReview.copy(goals = previewWeeklyReview.goals.drop(1) + RankedGoal("sleep", "Sleep more"))
        send(WeeklyReviewEvent.Save)
        assertEquals(repository.refusal, state.error)
        assertEquals("Three runs", state.draft?.priorities?.first())
        assertEquals(listOf("read", "deck", "sleep"), state.goals.map { it.id })
        assertFalse(state.saving)
    }

    @Test
    fun `what was chosen and the step come back after the process ended`() {
        watch(model.state)
        send(WeeklyReviewEvent.Next, WeeklyReviewEvent.Prioritize(0, "Three runs"), WeeklyReviewEvent.Move("read", 0))
        val again = model()
        assertEquals(WeekStep.Priorities, again.state.value.step)
        watch(again.state)
        assertEquals("Three runs", again.state.value.draft?.priorities?.first())
        assertEquals("read", again.state.value.draft?.goalOrder?.first())
        assertTrue(again.state.value.isHeld)
    }

    @Test
    fun `what was chosen for one week is not kept for another`() {
        watch(model.state)
        send(WeeklyReviewEvent.Next, WeeklyReviewEvent.Prioritize(0, "Three runs"))
        repository.review = previewWeeklyReview.copy(planning = previewWeeklyReview.planning.plusWeeks(1))
        val again = model()
        watch(again.state)
        assertEquals(WeekDraft.of(repository.review), again.state.value.draft)
        assertEquals(WeekStep.Week, again.state.value.step)
    }

    @Test
    fun `a week saved is not the next one saved`() {
        watch(model.state)
        send(WeeklyReviewEvent.Save)
        assertTrue(state.isDone)
        repository.review = previewWeeklyReview.copy(planning = previewWeeklyReview.planning.plusWeeks(1))
        send(WeeklyReviewEvent.Retry)
        assertFalse(state.isDone)
    }

    @Test
    fun `a review asked for before a save and answered after it is asked for again`() {
        repository.unread = offline
        watch(model.state)
        repository.unread = null
        send(WeeklyReviewEvent.Retry)
        send(WeeklyReviewEvent.PickVolume(WeekVolume.Build))
        val answer = CompletableDeferred<Unit>()
        repository.readGate = answer
        send(WeeklyReviewEvent.Retry)
        send(WeeklyReviewEvent.Save)
        repository.review = previewWeeklyReview.copy(current = WeekFocus(emptyList(), WeekVolume.Build))
        answer.complete(Unit)
        settle()
        assertEquals(WeekVolume.Build, state.draft?.volume)
        assertTrue(state.isDone)
    }

    @Test
    fun `Back does nothing while it is saving, and leaves at once with no review to go back through`() {
        watch(model.state)
        send(WeeklyReviewEvent.Next)
        repository.gate = CompletableDeferred()
        send(WeeklyReviewEvent.Save, WeeklyReviewEvent.Back)
        assertEquals(WeekStep.Priorities, state.step)
        repository.unread = offline
        val again = model()
        watch(again.state)
        assertEquals(WeekStep.Priorities, again.state.value.step)
        again.onEvent(WeeklyReviewEvent.Back)
        assertEquals(listOf<Route>(Sheet.WeeklyReview), navigator.closed)
    }

    @Test
    fun `once saved, nothing is left to bring back`() {
        watch(model.state)
        send(WeeklyReviewEvent.Prioritize(0, "Three runs"))
        send(WeeklyReviewEvent.Save)
        assertNull(model().state.value.draft)
    }

    @Test
    fun `it says when it is saving, and a second tap does not save twice`() {
        watch(model.state)
        repository.gate = CompletableDeferred()
        send(WeeklyReviewEvent.Save, WeeklyReviewEvent.Save)
        assertTrue(state.saving && state.isHeld)
        repository.gate?.complete(Unit)
        settle()
        assertEquals(1, repository.saved.size)
    }

    @Test
    fun `a review that did not load can be asked for again`() {
        repository.unread = offline
        watch(model.state)
        assertEquals(Loadable.Failed(offline), state.page.content)
        repository.unread = null
        send(WeeklyReviewEvent.Retry)
        assertEquals(previewWeeklyReview, state.review)
    }
}
