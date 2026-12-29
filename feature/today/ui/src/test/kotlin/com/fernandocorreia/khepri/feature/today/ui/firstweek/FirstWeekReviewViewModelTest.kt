package com.fernandocorreia.khepri.feature.today.ui.firstweek

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.today.domain.model.FirstWeekReview
import com.fernandocorreia.khepri.feature.today.domain.usecase.FinishFirstWeek
import com.fernandocorreia.khepri.feature.today.domain.usecase.TodayCardReads
import com.fernandocorreia.khepri.feature.today.ui.FakeNavigator
import com.fernandocorreia.khepri.feature.today.ui.FakeTodayCards
import com.fernandocorreia.khepri.feature.today.ui.OFFLINE
import com.fernandocorreia.khepri.feature.today.ui.firstWeek
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class FirstWeekReviewViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val reviewed =
        firstWeek(day = 7, status = "finished").copy(review = FirstWeekReview("Five of seven nights.", daysDone = 5))
    private val cards = FakeTodayCards().apply { finishAnswer = Outcome.Ok(reviewed) }
    private val bus = FakeDataChangeBus()
    private val navigator = FakeNavigator()
    private val scope = CoroutineScope(SupervisorJob())
    private val model by lazy {
        val writes = AccountWrites(CoroutineScope(scope.coroutineContext + main.dispatcher))
        FirstWeekReviewViewModel(FinishFirstWeek(cards, bus, writes), TodayCardReads(cards), navigator).also {
            settle()
        }
    }
    private val content = Loadable.Content(FirstWeekReviewed("Five of seven nights.", daysDone = 5, totalDays = 7))

    private fun settle() = main.dispatcher.scheduler.runCurrent()

    @AfterEach fun stop() = scope.cancel()

    @Test
    fun `opening finishes once and shows the review`() {
        assertEquals(content, model.state.value)
        assertEquals(listOf("finish"), cards.calls)
        assertEquals(listOf(DataScope.Day), bus.emitted)
    }

    @Test
    fun `rotating finishes once`() {
        repeat(2) {
            val watching = scope.launch(main.dispatcher) { model.state.collect {} }
            settle()
            watching.cancel()
        }
        assertEquals(listOf("finish"), cards.calls)
    }

    @Test
    fun `a refused finish falls back to the stored review`() {
        cards.finishAnswer = Outcome.Err(AppError.Conflict("Already finished.", newerVersionJson = null))
        cards.week = Outcome.Ok(reviewed)
        assertEquals(content, model.state.value)
    }

    @Test
    fun `no review anywhere is an error, and Try Again asks again`() {
        cards.finishAnswer = OFFLINE
        cards.week = Outcome.Ok(firstWeek())
        assertEquals(Loadable.Failed(OFFLINE.error), model.state.value)
        cards.finishAnswer = Outcome.Ok(reviewed)
        model.onEvent(FirstWeekReviewEvent.Retry)
        model.onEvent(FirstWeekReviewEvent.Retry)
        assertEquals(Loadable.Loading, model.state.value)
        settle()
        assertEquals(content, model.state.value)
        assertEquals(listOf("finish", "week", "finish"), cards.calls)
    }

    @Test
    fun `an answer without a review is an error, not a wait`() {
        cards.finishAnswer = Outcome.Ok(firstWeek())
        assertEquals(Loadable.Failed(AppError.InvalidResponse), model.state.value)
    }

    @Test
    fun `signed out shows nothing`() {
        cards.finishAnswer = Outcome.Err(AppError.SignedOut)
        cards.week = Outcome.Err(AppError.SignedOut)
        assertEquals(Loadable.Loading, model.state.value)
    }

    @Test
    fun `a link closes the sheet, then opens its screen`() {
        model.onEvent(FirstWeekReviewEvent.Open(NextStep.Training))
        assertEquals(listOf("close", "open"), navigator.steps)
        assertEquals(listOf<Route>(Sheet.FirstWeekReview), navigator.closed)
        model.onEvent(FirstWeekReviewEvent.Open(NextStep.Habit))
        model.onEvent(FirstWeekReviewEvent.Open(NextStep.Crew))
        assertEquals(
            listOf<Any>(
                AppDestination.Tab(AppTab.Training),
                AppDestination.Section("care"),
                AppDestination.Section("crews"),
            ),
            navigator.opened,
        )
    }

    @Test
    fun `Done closes the sheet`() {
        model.onEvent(FirstWeekReviewEvent.Done)
        assertEquals(listOf<Route>(Sheet.FirstWeekReview), navigator.closed)
    }
}
