package com.fernandocorreia.khepri.feature.today.ui.today

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.core.ui.ActionState
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.today.domain.model.Day
import com.fernandocorreia.khepri.feature.today.domain.model.YourWeek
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
import com.fernandocorreia.khepri.feature.today.ui.day
import com.fernandocorreia.khepri.feature.today.ui.emptyToday
import com.fernandocorreia.khepri.feature.today.ui.fullDay
import com.fernandocorreia.khepri.feature.today.ui.myday.DayCardKind
import com.fernandocorreia.khepri.feature.today.ui.today
import com.fernandocorreia.khepri.feature.today.ui.trends
import java.time.Duration
import java.time.ZoneId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

/** Plain tests on a hand-advanced Main: `stateIn` and `viewModelScope` launches only run when the scheduler runs. */
class TodayViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val repository = FakeTodayRepository()
    private val navigator = FakeNavigator()
    private val bus = FakeDataChangeBus()
    private var clock = MovableClock(NOW, ZONE)
    private val watching = CoroutineScope(SupervisorJob())
    private val saved = SavedStateHandle()
    private var weekResult: Outcome<YourWeek> = Outcome.Ok(previewWeek)
    private var weekGate: CompletableDeferred<Unit>? = null

    /** Built inside each test, after the extension has set Main. */
    private val model by lazy {
        TodayViewModel(
            ObserveToday(repository),
            ObserveDay(repository),
            RefreshToday(repository),
            RefreshDay(repository),
            StartFast(repository, bus, immediateAccountWrites()),
            StopFast(repository, bus, immediateAccountWrites()),
            LoadDayTrends(repository),
            LoadYourWeek {
                weekGate?.await()
                weekResult
            },
            FakeTodayCards().holder(bus),
            FakeFitness().reader(clock),
            navigator,
            clock,
            bus,
            saved,
        )
    }

    private val state
        get() = model.state.value

    private fun settle() = main.dispatcher.scheduler.runCurrent()

    private fun watch(): Job {
        val job = watching.launch(main.dispatcher) { model.state.collect {} }
        settle()
        return job
    }

    private fun stored(value: com.fernandocorreia.khepri.feature.today.domain.model.Today, ago: Duration = HOUR) {
        repository.today.value = Cached(value, NOW.minus(ago))
    }

    @AfterEach fun stopWatching() = watching.cancel()

    @Test
    fun `the week comes when it is read, stays when a refresh fails, and opens the recap`() {
        stored(today)
        repository.day(TODAY).value = Cached(day(), NOW)
        weekResult = Outcome.Err(AppError.Network(interrupted = false))
        watch()
        assertNull(state.week)
        assertEquals(Loadable.Content(today), state.today)
        weekResult = Outcome.Ok(previewWeek)
        model.onEvent(TodayEvent.Reload)
        settle()
        assertEquals(previewWeek, state.week)
        weekResult = Outcome.Err(AppError.Network(interrupted = false))
        model.onEvent(TodayEvent.Reload)
        settle()
        assertEquals(previewWeek, state.week)
        model.onEvent(TodayEvent.OpenRecap)
        assertEquals(listOf<Any>(Sheet.Recap), navigator.opened)
    }

    @Test
    fun `a pull is over when the day is read, however long the week takes`() {
        stored(today)
        repository.day(TODAY).value = Cached(day(), NOW)
        watch()
        weekGate = CompletableDeferred()
        model.onEvent(TodayEvent.Refresh)
        settle()
        assertEquals(Loadable.Content(today), state.today)
        weekResult = Outcome.Ok(previewWeek.copy(workouts = 9))
        weekGate?.complete(Unit)
        settle()
        assertEquals(9, state.week?.workouts)
    }

    @Test
    fun `content waits for the day for 2 s, then shows without it`() {
        stored(today)
        repository.gate = CompletableDeferred()
        watch()
        main.dispatcher.scheduler.advanceTimeBy(1_999)
        settle()
        assertEquals(Loadable.Loading, state.today)
        main.dispatcher.scheduler.advanceTimeBy(1)
        settle()
        assertEquals(Loadable.Content(today), state.today)
        assertEquals(Loadable.Loading, state.day)
    }

    @Test
    fun `content shows at once when Today and the day are both stored`() {
        stored(today)
        repository.day(TODAY).value = Cached(day(), NOW)
        watch()
        assertEquals(Loadable.Content(today), state.today)
        assertEquals(Loadable.Content(day()), state.day)
    }

    @Test
    fun `a failed refresh keeps the content and marks it stale, naming the weekday when it is from yesterday`() {
        stored(today, ago = Duration.ofHours(11))
        repository.day(TODAY).value = Cached(day(), NOW)
        repository.todayResult = Outcome.Err(AppError.Network(interrupted = false))
        watch()
        assertEquals(Loadable.Content(today), state.today)
        assertEquals(Staleness(NOW.minus(Duration.ofHours(11)), StaleReason.Offline, ZONE), state.stale)
    }

    @Test
    fun `yesterday's Today is marked while its refresh runs, so it never reads as today's`() {
        stored(today, ago = Duration.ofHours(11))
        repository.day(TODAY).value = Cached(day(), NOW)
        repository.gate = CompletableDeferred()
        watch()
        assertEquals(Staleness(NOW.minus(Duration.ofHours(11)), StaleReason.Earlier, ZONE), state.stale)
    }

    @Test
    fun `a server failure says not updated, and a storage failure shows the answer as current`() {
        repository.today.value = Cached(today, NOW.minus(HOUR), refreshError = AppError.Server(500, null, null))
        repository.day(TODAY).value = Cached(day(), NOW)
        repository.gate = CompletableDeferred()
        watch()
        assertEquals(Staleness(NOW.minus(HOUR), StaleReason.NotUpdated, ZONE), state.stale)
        repository.today.value = Cached(today, NOW, refreshError = AppError.Storage)
        main.dispatcher.scheduler.runCurrent()
        assertEquals(null, state.stale)
    }

    @Test
    fun `an error the repository kept marks the stored Today offline`() {
        val offline = AppError.Network(interrupted = false)
        repository.today.value = Cached(today, NOW.minus(HOUR), refreshError = offline)
        repository.day(TODAY).value = Cached(day(), NOW)
        repository.gate = CompletableDeferred()
        watch()
        assertEquals(Staleness(NOW.minus(HOUR), StaleReason.Offline, ZONE), state.stale)
    }

    @Test
    fun `back in the foreground after the screen stopped watching refreshes once`() {
        stored(today)
        val first = watch()
        assertEquals(1, repository.todayRefreshes)
        first.cancel()
        main.dispatcher.scheduler.advanceTimeBy(6_000)
        settle()
        // The state's restart and the screen's start land together, before the network answers.
        repository.gate = CompletableDeferred()
        watch()
        model.onEvent(TodayEvent.Reload)
        repository.gate?.complete(Unit)
        settle()
        assertEquals(2, repository.todayRefreshes)
    }

    @Test
    fun `an appear, a pull or a reload during a refresh join it`() {
        stored(today)
        repository.gate = CompletableDeferred()
        watch()
        model.onEvent(TodayEvent.Reload)
        model.onEvent(TodayEvent.Refresh)
        settle()
        repository.gate?.complete(Unit)
        settle()
        assertEquals(1, repository.todayRefreshes)
    }

    @Test
    fun `stepping back after midnight steps from the new today`() {
        stored(today)
        watch()
        clock.now = NOW.plus(Duration.ofDays(1))
        model.onEvent(TodayEvent.PreviousDay)
        settle()
        assertEquals(TODAY, state.date)
        assertEquals(false, state.isToday)
    }

    @Test
    fun `the screen reads every time in the app clock's zone`() {
        clock = MovableClock(NOW, ZoneId.of("Asia/Tokyo"))
        stored(today)
        watch()
        assertEquals(ZoneId.of("Asia/Tokyo"), state.zone)
        assertEquals(ZoneId.of("Asia/Tokyo"), state.sheet.zone)
    }

    @Test
    fun `a refresh that succeeds shows no staleness`() {
        stored(today)
        repository.day(TODAY).value = Cached(day(), NOW)
        watch()
        assertNull(state.stale)
    }

    @Test
    fun `nothing stored and a failed refresh fails the screen, and a retry that works shows content`() {
        val offline = AppError.Network(interrupted = false)
        repository.todayResult = Outcome.Err(offline)
        repository.dayResult = Outcome.Err(offline)
        watch()
        assertEquals(Loadable.Failed(offline), state.today)
        repository.todayResult = Outcome.Ok(Unit)
        repository.dayResult = Outcome.Ok(Unit)
        model.onEvent(TodayEvent.Refresh)
        stored(today)
        settle()
        assertInstanceOf(Loadable.Content::class.java, state.today)
    }

    @Test
    fun `a refresh dropped by sign-out with nothing stored keeps loading`() {
        repository.todayResult = Outcome.Err(AppError.SignedOut)
        repository.dayResult = Outcome.Err(AppError.SignedOut)
        watch()
        main.dispatcher.scheduler.advanceTimeBy(2_001)
        settle()
        assertEquals(Loadable.Loading, state.today)
    }

    @Test
    fun `stepping days observes each day, next steps past today, and stepping onto today follows it again`() {
        stored(today)
        watch()
        model.onEvent(TodayEvent.NextDay)
        settle()
        assertEquals(TODAY.plusDays(1), state.date)
        assertEquals(false, state.isToday)
        assertTrue(TODAY.plusDays(1) in repository.dayRefreshes)
        model.onEvent(TodayEvent.PreviousDay)
        settle()
        assertEquals(TODAY, state.date)
        assertNull(saved.get<String>(TodayViewModel.SELECTED_DAY))
        model.onEvent(TodayEvent.PreviousDay)
        settle()
        assertEquals(TODAY.minusDays(1), state.date)
        assertEquals(false, state.isToday)
        assertTrue(TODAY.minusDays(1) in repository.observedDays)
        assertTrue(TODAY.minusDays(1) in repository.dayRefreshes)
        model.onEvent(TodayEvent.PreviousDay)
        model.onEvent(TodayEvent.NextDay)
        settle()
        assertEquals(TODAY.minusDays(1), state.date)
        model.onEvent(TodayEvent.GoToToday)
        settle()
        assertEquals(TODAY, state.date)
        assertTrue(state.isToday)
    }

    @Test
    fun `a day change, a reload and a re-selected tab each refresh once`() {
        stored(today)
        watch()
        assertEquals(1, repository.todayRefreshes)
        bus.changed(DataScope.Day)
        settle()
        assertEquals(2, repository.todayRefreshes)
        model.onEvent(TodayEvent.Reload)
        settle()
        assertEquals(3, repository.todayRefreshes)
        assertEquals(listOf(TODAY, TODAY, TODAY), repository.dayRefreshes)
    }

    @Test
    fun `writes during a refresh run it once more afterwards`() {
        stored(today)
        repository.gate = CompletableDeferred()
        watch()
        bus.changed(DataScope.Day)
        bus.changed(DataScope.Training)
        settle()
        assertEquals(1, repository.todayRefreshes)
        repository.gate?.complete(Unit)
        settle()
        assertEquals(2, repository.todayRefreshes)
    }

    @Test
    fun `pull to refresh shows the indicator until it ends`() {
        stored(today)
        repository.day(TODAY).value = Cached(day(), NOW)
        watch()
        repository.gate = CompletableDeferred()
        model.onEvent(TodayEvent.Refresh)
        settle()
        assertEquals(Loadable.Content(today, refreshing = true), state.today)
        repository.gate?.complete(Unit)
        settle()
        assertEquals(Loadable.Content(today), state.today)
    }

    @Test
    fun `a screen left on today moves to the new day after midnight`() {
        stored(today)
        watch()
        clock.now = NOW.plus(Duration.ofDays(1))
        model.onEvent(TodayEvent.Reload)
        settle()
        assertEquals(TODAY.plusDays(1), state.date)
        assertTrue(TODAY.plusDays(1) in repository.dayRefreshes)
    }

    @Test
    fun `the next step opens its link, and a check-in step opens the check-in`() {
        stored(today)
        watch()
        main.dispatcher.scheduler.advanceTimeBy(2_001)
        settle()
        model.onEvent(TodayEvent.OpenNextStep)
        stored(emptyToday)
        settle()
        model.onEvent(TodayEvent.OpenNextStep)
        model.onEvent(TodayEvent.OpenCheckIn)
        assertEquals(
            listOf("/app/training/next", AppDestination.CheckInFlow, AppDestination.CheckInFlow),
            navigator.opened,
        )
    }

    @Test
    fun `trends load in the same round as the day, and every refresh loads them again`() {
        val first = trends(headline = 72.4)
        repository.trendsResult = Outcome.Ok(first)
        showing(day())
        assertEquals(Loadable.Content(first), state.trends)
        assertEquals(1, repository.trendRequests)
        val second = trends(headline = 72.1)
        repository.trendsResult = Outcome.Ok(second)
        model.onEvent(TodayEvent.Refresh)
        settle()
        assertEquals(Loadable.Content(second), state.trends)
        assertEquals(2, repository.trendRequests)
        assertEquals(2, repository.dayRefreshes.size)
    }

    @Test
    fun `a failed trends refresh keeps the trends on screen`() {
        val loaded = trends(headline = 72.4)
        repository.trendsResult = Outcome.Ok(loaded)
        showing(day())
        repository.trendsResult = Outcome.Err(AppError.Network(interrupted = false))
        model.onEvent(TodayEvent.Refresh)
        settle()
        assertEquals(Loadable.Content(loaded), state.trends)
        assertEquals(Loadable.Content(day()), state.day)
    }

    @Test
    fun `trends that never loaded fail quietly`() {
        repository.trendsResult = Outcome.Err(AppError.Network(interrupted = false))
        showing(day())
        assertInstanceOf(Loadable.Failed::class.java, state.trends)
        assertEquals(Loadable.Content(day()), state.day)
    }

    @Test
    fun `a timeline entry's link opens through the navigator`() {
        showing(day())
        model.onEvent(TodayEvent.OpenLink("/app/nutrition/log"))
        assertEquals(listOf<Any>("/app/nutrition/log"), navigator.opened)
    }

    @Test
    fun `today's timeline reads now from the app clock`() {
        showing(day())
        clock.now = NOW.plus(Duration.ofMinutes(5))
        main.dispatcher.scheduler.advanceTimeBy(5 * 60_000L)
        settle()
        assertEquals(NOW.plus(Duration.ofMinutes(5)), (state.day as Loadable.Content).value.now)
    }

    @Test
    fun `a screen left on over midnight moves to the new day and refreshes on the next minute`() {
        showing(day())
        val midnight = TODAY.plusDays(1).atStartOfDay(ZONE).toInstant()
        clock.now = midnight.plusSeconds(1)
        main.dispatcher.scheduler.advanceTimeBy(60_000L)
        settle()
        assertEquals(TODAY.plusDays(1), state.date)
        assertEquals(listOf(TODAY, TODAY.plusDays(1)), repository.dayRefreshes)
        assertEquals(2, repository.trendRequests)
    }

    @Test
    fun `a minute on the same day refreshes nothing`() {
        showing(day())
        clock.now = NOW.plus(Duration.ofMinutes(1))
        main.dispatcher.scheduler.advanceTimeBy(60_000L)
        settle()
        assertEquals(TODAY, state.date)
        assertEquals(listOf(TODAY), repository.dayRefreshes)
    }

    private fun showing(value: Day) {
        stored(today)
        repository.day(value.date).value = Cached(value, NOW)
        watch()
    }

    @Test
    fun `starting a fast runs once and stays Running until the day has reloaded, then closes the sheet`() {
        showing(day())
        model.onEvent(TodayEvent.OpenCard(DayCardKind.Fast))
        repository.fastGate = CompletableDeferred()
        model.onEvent(TodayEvent.StartFast(16))
        model.onEvent(TodayEvent.StartFast(16))
        settle()
        assertEquals(ActionState.Running, state.sheet.fastAction)
        assertEquals(16, state.sheet.startingHours)
        assertEquals(DayCardKind.Fast, state.sheet.openCard)
        repository.gate = CompletableDeferred()
        repository.fastGate?.complete(Unit)
        settle()
        assertEquals(listOf(16), repository.startedFasts)
        assertEquals(2, repository.todayRefreshes)
        assertEquals(ActionState.Running, state.sheet.fastAction, "the reload has not answered yet")
        assertEquals(DayCardKind.Fast, state.sheet.openCard)
        repository.gate?.complete(Unit)
        settle()
        assertEquals(ActionState.Idle, state.sheet.fastAction)
        assertNull(state.sheet.startingHours)
        assertNull(state.sheet.openCard)
        assertEquals(listOf(DataScope.Day), bus.emitted)
        assertEquals(2, repository.todayRefreshes)
    }

    @Test
    fun `a write that lands during a refresh waits for the round after it`() {
        showing(day())
        model.onEvent(TodayEvent.OpenCard(DayCardKind.Fast))
        repository.gate = CompletableDeferred()
        model.onEvent(TodayEvent.Reload)
        settle()
        assertEquals(2, repository.todayRefreshes)
        model.onEvent(TodayEvent.StartFast(16))
        settle()
        val first = repository.gate
        repository.gate = CompletableDeferred()
        first?.complete(Unit)
        settle()
        assertEquals(3, repository.todayRefreshes, "one more round for the write")
        assertEquals(ActionState.Running, state.sheet.fastAction)
        repository.gate?.complete(Unit)
        settle()
        assertEquals(ActionState.Idle, state.sheet.fastAction)
        assertNull(state.sheet.openCard)
    }

    @Test
    fun `a failed start shows the error in the sheet and keeps the day`() {
        val offline = AppError.Network(interrupted = false)
        showing(day())
        model.onEvent(TodayEvent.OpenCard(DayCardKind.Fast))
        repository.fastResult = Outcome.Err(offline)
        model.onEvent(TodayEvent.StartFast(16))
        settle()
        assertEquals(ActionState.Failed(offline), state.sheet.fastAction)
        assertEquals(DayCardKind.Fast, state.sheet.openCard)
        assertEquals(Loadable.Content(day()), state.day)
        assertTrue(bus.emitted.isEmpty())
        assertEquals(2, repository.todayRefreshes, "a failed write still reloads, as iOS")
        assertEquals(listOf(TODAY, TODAY), repository.dayRefreshes)
        model.onEvent(TodayEvent.OpenCard(DayCardKind.Fast))
        settle()
        assertEquals(ActionState.Failed(offline), state.sheet.fastAction, "opening keeps it")
        model.onEvent(TodayEvent.CloseCard)
        settle()
        assertEquals(ActionState.Idle, state.sheet.fastAction)
        assertNull(state.sheet.openCard)
    }

    @Test
    fun `ending a running fast runs once and closes the sheet, and a failed end stays in it`() {
        showing(fullDay())
        model.onEvent(TodayEvent.OpenCard(DayCardKind.Fast))
        model.onEvent(TodayEvent.StartFast(12))
        repository.fastGate = CompletableDeferred()
        model.onEvent(TodayEvent.StopFast)
        settle()
        assertEquals(ActionState.Running, state.sheet.fastAction)
        repository.fastGate?.complete(Unit)
        settle()
        assertEquals(1, repository.fastStops)
        assertTrue(repository.startedFasts.isEmpty(), "a running fast offers no start")
        assertNull(state.sheet.openCard)
        val refused = AppError.Server(status = 500, message = null, code = null)
        repository.fastGate = null
        repository.fastResult = Outcome.Err(refused)
        model.onEvent(TodayEvent.OpenCard(DayCardKind.Fast))
        model.onEvent(TodayEvent.StopFast)
        settle()
        assertEquals(ActionState.Failed(refused), state.sheet.fastAction)
        assertEquals(DayCardKind.Fast, state.sheet.openCard)
        assertEquals(Loadable.Content(fullDay()), state.day)
    }

    @Test
    fun `a past day offers the presets, as iOS, but never End`() {
        stored(today)
        watch()
        model.onEvent(TodayEvent.PreviousDay)
        settle()
        val yesterday = TODAY.minusDays(1)
        repository.day(yesterday).value = Cached(fullDay(yesterday), NOW)
        settle()
        model.onEvent(TodayEvent.OpenCard(DayCardKind.Fast))
        model.onEvent(TodayEvent.StopFast)
        model.onEvent(TodayEvent.StartFast(16))
        settle()
        assertEquals(0, repository.fastStops)
        assertEquals(listOf(16), repository.startedFasts)
        assertEquals(ActionState.Idle, state.sheet.fastAction)
        assertNull(state.sheet.openCard)
        assertEquals(yesterday, repository.dayRefreshes.last(), "the day on screen reloads")
    }

    @Test
    fun `a failure that lands after the sheet was dismissed stays until the next close or write`() {
        val offline = AppError.Network(interrupted = false)
        showing(day())
        model.onEvent(TodayEvent.OpenCard(DayCardKind.Fast))
        repository.fastGate = CompletableDeferred()
        repository.fastResult = Outcome.Err(offline)
        model.onEvent(TodayEvent.StartFast(18))
        settle()
        model.onEvent(TodayEvent.CloseCard)
        repository.fastGate?.complete(Unit)
        settle()
        assertEquals(ActionState.Failed(offline), state.sheet.fastAction)
        model.onEvent(TodayEvent.OpenCard(DayCardKind.Sleep))
        model.onEvent(TodayEvent.CloseCard)
        model.onEvent(TodayEvent.OpenCheckIn)
        settle()
        assertEquals(ActionState.Failed(offline), state.sheet.fastAction, "no other sheet clears it")
        model.onEvent(TodayEvent.OpenCard(DayCardKind.Fast))
        settle()
        assertEquals(ActionState.Failed(offline), state.sheet.fastAction)
        repository.fastGate = null
        repository.fastResult = Outcome.Ok(Unit)
        model.onEvent(TodayEvent.StartFast(18))
        settle()
        assertEquals(ActionState.Idle, state.sheet.fastAction)
        assertNull(state.sheet.openCard)
    }

    @Test
    fun `a write that saves while another card is open leaves that card open`() {
        showing(day())
        model.onEvent(TodayEvent.OpenCard(DayCardKind.Fast))
        repository.fastGate = CompletableDeferred()
        model.onEvent(TodayEvent.StartFast(12))
        settle()
        model.onEvent(TodayEvent.CloseCard)
        model.onEvent(TodayEvent.OpenCard(DayCardKind.Sleep))
        repository.fastGate?.complete(Unit)
        settle()
        assertEquals(ActionState.Idle, state.sheet.fastAction)
        assertEquals(DayCardKind.Sleep, state.sheet.openCard)
    }

    @Test
    fun `a write dropped by sign-out shows nothing and reloads nothing`() {
        showing(day())
        model.onEvent(TodayEvent.OpenCard(DayCardKind.Fast))
        repository.fastResult = Outcome.Err(AppError.SignedOut)
        model.onEvent(TodayEvent.StartFast(16))
        settle()
        assertEquals(ActionState.Idle, state.sheet.fastAction)
        assertEquals(DayCardKind.Fast, state.sheet.openCard)
        assertEquals(1, repository.todayRefreshes)
    }

    @Test
    fun `a running fast keeps counting while the screen is watched`() {
        showing(fullDay())
        assertEquals(785, (state.day as Loadable.Content).value.fast?.elapsedMinutes)
        clock.now = NOW.plus(Duration.ofMinutes(2))
        main.dispatcher.scheduler.advanceTimeBy(60_001)
        settle()
        assertEquals(787, (state.day as Loadable.Content).value.fast?.elapsedMinutes)
    }

    @Test
    fun `the stepped-to day is kept in saved state`() {
        stored(today)
        watch()
        model.onEvent(TodayEvent.PreviousDay)
        settle()
        assertEquals(TODAY.minusDays(1).toString(), saved.get<String>(TodayViewModel.SELECTED_DAY))
    }

    @Test
    fun `a restored day opens on that day with its sheet`() {
        saved[TodayViewModel.SELECTED_DAY] = TODAY.minusDays(2).toString()
        saved[DaySheets.OPEN_CARD] = DayCardKind.Sleep.ordinal
        showing(fullDay(TODAY.minusDays(2)))
        assertEquals(TODAY.minusDays(2), state.date)
        assertEquals(DayCardKind.Sleep, state.sheet.openCard)
        assertTrue(state.day is Loadable.Content)
    }

    @Test
    fun `a restored today follows today across midnight`() {
        saved[TodayViewModel.SELECTED_DAY] = TODAY.toString()
        stored(today)
        watch()
        assertNull(saved.get<String>(TodayViewModel.SELECTED_DAY))
        clock.now = NOW.plus(Duration.ofDays(1))
        model.onEvent(TodayEvent.Reload)
        settle()
        assertEquals(TODAY.plusDays(1), state.date)
    }

    @Test
    fun `the open card is kept by its ordinal, and check-in from the streak sheet closes it first`() {
        showing(day())
        model.onEvent(TodayEvent.OpenCard(DayCardKind.Streak))
        settle()
        assertEquals(DayCardKind.Streak.ordinal, saved.get<Int>(DaySheets.OPEN_CARD))
        assertEquals(DayCardKind.Streak, state.sheet.openCard)
        model.onEvent(TodayEvent.OpenCheckIn)
        settle()
        assertNull(state.sheet.openCard)
        assertEquals(listOf<Any>(AppDestination.CheckInFlow), navigator.opened)
    }

    @Test
    fun `a card saved before a restart opens again`() {
        saved[DaySheets.OPEN_CARD] = DayCardKind.Sleep.ordinal
        showing(day())
        assertEquals(DayCardKind.Sleep, state.sheet.openCard)
    }

    private companion object {
        val HOUR: Duration = Duration.ofHours(1)
    }
}
