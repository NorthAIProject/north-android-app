package com.fernandocorreia.khepri.feature.today.ui.today

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.common.FitnessReading
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DailyAmount
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.FitnessSnapshot
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.today.domain.usecase.LoadDayTrends
import com.fernandocorreia.khepri.feature.today.domain.usecase.LoadYourWeek
import com.fernandocorreia.khepri.feature.today.domain.usecase.ObserveDay
import com.fernandocorreia.khepri.feature.today.domain.usecase.ObserveToday
import com.fernandocorreia.khepri.feature.today.domain.usecase.RefreshDay
import com.fernandocorreia.khepri.feature.today.domain.usecase.RefreshToday
import com.fernandocorreia.khepri.feature.today.domain.usecase.StartFast
import com.fernandocorreia.khepri.feature.today.domain.usecase.StopFast
import com.fernandocorreia.khepri.feature.today.ui.FakeFitness
import com.fernandocorreia.khepri.feature.today.ui.FakeNavigator
import com.fernandocorreia.khepri.feature.today.ui.FakeTodayCards
import com.fernandocorreia.khepri.feature.today.ui.FakeTodayRepository
import com.fernandocorreia.khepri.feature.today.ui.MovableClock
import com.fernandocorreia.khepri.feature.today.ui.NOW
import com.fernandocorreia.khepri.feature.today.ui.TODAY
import com.fernandocorreia.khepri.feature.today.ui.ZONE
import com.fernandocorreia.khepri.feature.today.ui.components.previewWeek
import com.fernandocorreia.khepri.feature.today.ui.day as dayFixture
import com.fernandocorreia.khepri.feature.today.ui.firstWeek
import com.fernandocorreia.khepri.feature.today.ui.lighterOffer
import com.fernandocorreia.khepri.feature.today.ui.missedSession
import com.fernandocorreia.khepri.feature.today.ui.today as todayFixture
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

/** Today's live cards through [TodayViewModel], over a page that is stored. */
class TodayLiveCardsTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val repository =
        FakeTodayRepository().apply {
            today.value = Cached(todayFixture, NOW)
            day(TODAY).value = Cached(dayFixture(), NOW)
        }
    private val fitness = FakeFitness()
    private val navigator = FakeNavigator()
    private val bus = FakeDataChangeBus()
    private val cards = FakeTodayCards()
    private val clock = MovableClock(NOW, ZONE)
    private val watching = CoroutineScope(SupervisorJob())

    private val model by lazy {
        TodayViewModel(
            ObserveToday(repository),
            ObserveDay(repository),
            RefreshToday(repository),
            RefreshDay(repository),
            StartFast(repository, bus, immediateAccountWrites()),
            StopFast(repository, bus, immediateAccountWrites()),
            LoadDayTrends(repository),
            LoadYourWeek { Outcome.Ok(previewWeek) },
            cards.holder(bus),
            fitness.reader(clock),
            navigator,
            clock,
            bus,
            SavedStateHandle(),
        )
    }

    private val state
        get() = model.state.value

    private fun settle() = main.dispatcher.scheduler.runCurrent()

    private fun watch() {
        watching.launch(main.dispatcher) { model.state.collect {} }
        settle()
    }

    @AfterEach fun stopWatching() = watching.cancel()

    @Test
    fun `the stored page does not wait for the cards`() {
        cards.message = Outcome.Ok(missedSession)
        val message = cards.hold("message")
        watch()
        assertEquals(Loadable.Content(todayFixture), state.today)
        assertEquals(CardsState(), state.cards)
        message.complete(Unit)
        settle()
        assertEquals(missedSession, state.cards.outreach)
    }

    @Test
    fun `a write anywhere reads the cards again, an answer shows and opening the review pushes its sheet`() {
        cards.week = Outcome.Ok(firstWeek(day = 7))
        watch()
        cards.message = Outcome.Ok(missedSession)
        cards.lighter = Outcome.Ok(lighterOffer)
        bus.changed(DataScope.Training)
        settle()
        assertEquals(missedSession, state.cards.outreach)
        model.onEvent(TodayEvent.AnswerOutreach("let_go"))
        model.onEvent(TodayEvent.ChooseLighter(lighter = true))
        model.onEvent(TodayEvent.MarkFirstWeekDone)
        settle()
        assertEquals(
            setOf("answer o1 let_go", "choose true", "done"),
            cards.calls.filter { " " in it || it == "done" }.toSet(),
        )
        model.onEvent(TodayEvent.OpenFirstWeekReview)
        assertEquals(listOf<Any>(Sheet.FirstWeekReview), navigator.opened)
    }

    @Test
    fun `at midnight yesterday's cards go and cannot be answered, though a refresh still hangs`() {
        cards.week = Outcome.Ok(firstWeek(day = 3))
        cards.lighter = Outcome.Ok(lighterOffer)
        watch()
        val network = CompletableDeferred<Unit>()
        repository.gate = network
        model.onEvent(TodayEvent.Reload)
        settle()
        assertEquals(lighterOffer, state.cards.lighterDay)

        val notOffered = lighterOffer.copy(offered = false)
        cards.week = Outcome.Ok(firstWeek(day = 4))
        cards.lighter = Outcome.Ok(notOffered)
        val week = cards.hold("week")
        val lighter = cards.hold("lighter")
        clock.now = TODAY.plusDays(1).atStartOfDay(ZONE).toInstant()
        main.dispatcher.scheduler.advanceTimeBy(60_000L)
        settle()
        assertEquals(CardsState(), state.cards)
        model.onEvent(TodayEvent.ChooseLighter(lighter = true))
        model.onEvent(TodayEvent.MarkFirstWeekDone)
        settle()
        assertEquals(emptyList<String>(), cards.calls.filter { it == "choose true" || it == "done" })

        // The new day's cards do not wait for the refresh that hangs.
        week.complete(Unit)
        lighter.complete(Unit)
        settle()
        assertEquals(4, state.cards.firstWeek?.day)
        assertEquals(notOffered, state.cards.lighterDay)
        network.complete(Unit)
        settle()
        assertEquals(4, state.cards.firstWeek?.day)
    }

    @Test
    fun `Update body pushes the body sheet`() {
        model.onEvent(TodayEvent.OpenBody)
        assertEquals(listOf<Any>(Sheet.Body), navigator.opened)
    }

    @Test
    fun `where nothing can be read there is no fitness week, and nothing is asked`() {
        watch()
        assertNull(state.fitness)
        assertTrue(fitness.asked.isEmpty())
    }

    @Test
    fun `the fitness week comes when it is read, stays when a read fails, and opens Fitness`() {
        val movement = FitnessSnapshot(steps = listOf(DailyAmount(TODAY, 4_200.0)))
        fitness.isAvailable = true
        fitness.answer = Outcome.Ok(movement)
        watch()
        assertEquals(FitnessReading(movement, ZONE), state.fitness)
        fitness.answer = Outcome.Err(AppError.Storage)
        model.onEvent(TodayEvent.Refresh)
        settle()
        assertEquals(listOf(TODAY, TODAY), fitness.asked)
        assertEquals(movement, state.fitness?.snapshot)
        model.onEvent(TodayEvent.OpenFitness)
        assertEquals(listOf<Any>(Route.Fitness), navigator.opened)
    }

    @Test
    fun `the fitness week is there from the start, empty, also when the first read fails`() {
        val empty = FitnessReading(FitnessSnapshot(), ZONE)
        fitness.isAvailable = true
        fitness.gate = CompletableDeferred()
        fitness.answer = Outcome.Err(AppError.Storage)
        watch()
        assertEquals(empty, state.fitness)
        fitness.gate?.complete(Unit)
        settle()
        assertEquals(empty, state.fitness)
    }

    @Test
    fun `a pull does not wait for the phone's health store`() {
        fitness.isAvailable = true
        watch()
        fitness.gate = CompletableDeferred()
        model.onEvent(TodayEvent.Refresh)
        settle()
        assertEquals(2, fitness.asked.size)
        assertEquals(Loadable.Content(todayFixture), state.today)
    }
}
