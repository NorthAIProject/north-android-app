package com.fernandocorreia.khepri.feature.today.ui.today

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.FitnessReader
import com.fernandocorreia.khepri.core.common.FitnessReading
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.today.domain.model.Day
import com.fernandocorreia.khepri.feature.today.domain.model.DayTrends
import com.fernandocorreia.khepri.feature.today.domain.model.Today
import com.fernandocorreia.khepri.feature.today.domain.model.YourWeek
import com.fernandocorreia.khepri.feature.today.domain.usecase.LoadDayTrends
import com.fernandocorreia.khepri.feature.today.domain.usecase.LoadYourWeek
import com.fernandocorreia.khepri.feature.today.domain.usecase.ObserveDay
import com.fernandocorreia.khepri.feature.today.domain.usecase.ObserveToday
import com.fernandocorreia.khepri.feature.today.domain.usecase.RefreshDay
import com.fernandocorreia.khepri.feature.today.domain.usecase.RefreshToday
import com.fernandocorreia.khepri.feature.today.domain.usecase.StartFast
import com.fernandocorreia.khepri.feature.today.domain.usecase.StopFast
import com.fernandocorreia.khepri.feature.today.ui.myday.FastControls
import com.fernandocorreia.khepri.feature.today.ui.myday.at
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * iOS `TodayScreen`: Today and My Day's day load beside each other, cache first. The screen waits for both, or
 * [PATIENCE_MS], before showing content. Refreshes run one at a time; a reason to refresh that lands during one runs
 * one more afterwards, so a write is never left showing its old value. The stepped-to day and the open My Day card are
 * kept in [SavedStateHandle]; a fast started or ended from its sheet closes the sheet once the day has reloaded. A
 * running fast's clock is worked out from the app clock, once a minute while the screen is watched; a minute that
 * crosses midnight moves the screen to the new day and refreshes.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TodayViewModel
@Inject
constructor(
    observeToday: ObserveToday,
    private val observeDay: ObserveDay,
    private val refreshToday: RefreshToday,
    private val refreshDay: RefreshDay,
    private val startFast: StartFast,
    private val stopFast: StopFast,
    loadTrends: LoadDayTrends,
    loadWeek: LoadYourWeek,
    cardsHolder: CardsHolder.Factory,
    fitnessReader: FitnessReader,
    private val navigator: Navigator,
    private val clock: Clock,
    bus: DataChangeBus,
    private val saved: SavedStateHandle,
) : ViewModel() {
    /** The stepped-to date; null follows today, so a screen left open over midnight moves on with it. */
    private var selected: LocalDate?
        get() = saved.get<String>(SELECTED_DAY)?.let(LocalDate::parse)
        set(value) {
            saved[SELECTED_DAY] = value?.toString()
        }

    /** Bumped on every refresh, so "today" is read again after midnight. */
    private val tick = MutableStateFlow(0)
    private val todayError = MutableStateFlow<AppError?>(null)
    private val dayErrors = MutableStateFlow<Map<LocalDate, AppError>>(emptyMap())
    private val pulling = MutableStateFlow(false)
    private val revealed = MutableStateFlow(false)
    private var refreshing: Job? = null
    private var again = false
    private var patience: Job? = null
    private val rounds = RefreshRounds()
    private val sheets = DaySheets(saved, viewModelScope, rounds) { launchRefresh(rerun = true) }
    private val trends = TrendsHolder(loadTrends)

    /** As iOS: one that does not load leaves the card as it was, or away. */
    private val week = WeekHolder(loadWeek, viewModelScope)
    private val fitness = FitnessHolder(fitnessReader, viewModelScope)
    private val cards = cardsHolder.create(viewModelScope)

    private val date: Flow<LocalDate> =
        combine(saved.getStateFlow<String?>(SELECTED_DAY, null), tick) { picked, _ ->
                picked?.let(LocalDate::parse) ?: today()
            }
            .distinctUntilChanged()

    private val minutes: Flow<Unit> = flow {
        var seen = today()
        while (true) {
            emit(Unit)
            delay(MINUTE_MS - clock.millis() % MINUTE_MS)
            if (today() != seen) {
                seen = today()
                tick.update { it + 1 }
                launchRefresh(rerun = true)
            }
        }
    }

    private val day: Flow<Pair<LocalDate, Cached<Day>?>> = date.flatMapLatest { d -> observeDay(d).map { d to it } }

    private val inputs: Flow<Inputs> =
        combine(
            combine(observeToday(), day, todayError, dayErrors, pulling) {
                today,
                (date, day),
                todayError,
                dayErrors,
                pull ->
                Inputs(today, todayError, date, day, dayErrors[date], pull)
            },
            trends.state,
            week.state,
            cards.state,
            fitness.state,
        ) { inputs, trends, week, cards, fitness ->
            inputs.copy(trends = trends, week = week, cards = cards, fitness = fitness)
        }

    val state: StateFlow<TodayUiState> =
        combine(inputs, revealed, tick, sheets.state, minutes) { inputs, revealed, _, sheet, _ ->
                render(inputs, revealed).copy(sheet = sheet.copy(zone = clock.zone), zone = clock.zone)
            }
            .onEach { if (it.today !is Loadable.Loading) revealed.value = true }
            .onStart {
                launchRefresh(rerun = false)
                startPatience()
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), TodayUiState(date = shown()))

    init {
        if (selected == today()) selected = null
        viewModelScope.launch {
            bus.reloads(*SHOWN.toTypedArray()).collect {
                rounds.asked()
                launchRefresh(rerun = true)
            }
        }
    }

    fun onEvent(event: TodayEvent) {
        when (event) {
            TodayEvent.Refresh -> {
                pulling.value = true
                launchRefresh(rerun = false)
            }
            TodayEvent.Reload -> launchRefresh(rerun = false)
            TodayEvent.PreviousDay -> step { pick(shown().minusDays(1)) }
            TodayEvent.NextDay -> step { pick(shown().plusDays(1)) }
            TodayEvent.GoToToday -> step { pick(today()) }
            TodayEvent.OpenNextStep -> openNextStep()
            TodayEvent.OpenCheckIn -> {
                sheets.close()
                navigator.open(AppDestination.CheckInFlow)
            }
            TodayEvent.OpenQuickAdd -> navigator.push(Sheet.QuickAdd)
            TodayEvent.OpenBody -> navigator.push(Sheet.Body)
            TodayEvent.OpenFitness -> navigator.push(Route.Fitness)
            TodayEvent.OpenRecap -> navigator.push(Sheet.Recap)
            TodayEvent.MarkFirstWeekDone -> cards.markDone()
            TodayEvent.OpenFirstWeekReview -> navigator.push(Sheet.FirstWeekReview)
            is TodayEvent.AnswerOutreach -> cards.answer(event.action)
            is TodayEvent.ChooseLighter -> cards.chooseLighter(event.lighter)
            is TodayEvent.OpenCard -> sheets.open(event.kind)
            TodayEvent.CloseCard -> sheets.close()
            is TodayEvent.StartFast ->
                sheets.saveFast(shownDay, FastControls.Start, event.hours) { startFast(event.hours) }
            TodayEvent.StopFast -> sheets.saveFast(shownDay, FastControls.End, hours = null) { stopFast() }
            is TodayEvent.OpenLink -> navigator.open(event.href)
        }
    }

    private fun today(): LocalDate = LocalDate.now(clock)

    private fun shown(): LocalDate = selected ?: today()

    private val shownDay: Day?
        get() = (state.value.day as? Loadable.Content)?.value

    /** Re-reads "today" first, so a screen that crossed midnight steps from the date it now shows. */
    private inline fun step(move: () -> Unit) {
        tick.update { it + 1 }
        move()
    }

    private fun pick(date: LocalDate) {
        val next = date.takeIf { it != today() }
        if (next == selected) return
        selected = next
        viewModelScope.launch { loadDay(date) }
    }

    private fun openNextStep() {
        val step = (state.value.today as? Loadable.Content)?.value?.nextStep ?: return
        // As iOS: a path this build does not map does nothing.
        if (step.kind == CHECK_IN) navigator.open(AppDestination.CheckInFlow) else navigator.open(step.href)
    }

    /**
     * Starts a refresh and returns at once, so stored content reaches the screen before the network answers. While one
     * runs, a write ([rerun]) asks for one more round after it, since the running round may have read the old value; an
     * appear, a pull or a foreground return joins the running round. The cards turn to a new day without waiting.
     */
    private fun launchRefresh(rerun: Boolean) {
        if (refreshing?.isActive == true) {
            cards.turnTo(today())
            if (rerun) again = true
            return
        }
        refreshing = viewModelScope.launch {
            do {
                again = false
                val mark = rounds.mark()
                tick.update { it + 1 }
                val date = shown()
                val today = launch { loadToday() }
                val trend = launch { trends.refresh() }
                week.refresh()
                fitness.refresh()
                cards.refresh(today())
                loadDay(date)
                today.join()
                trend.join()
                rounds.finished(mark)
            } while (again)
            pulling.value = false
        }
    }

    private suspend fun loadToday() {
        val result = refreshToday()
        todayError.value = (result as? Outcome.Err)?.error?.takeUnless { it is AppError.SignedOut }
    }

    private suspend fun loadDay(date: LocalDate) {
        val error = (refreshDay(date) as? Outcome.Err)?.error?.takeUnless { it is AppError.SignedOut }
        dayErrors.update { if (error == null) it - date else it + (date to error) }
    }

    private fun startPatience() {
        if (revealed.value || patience?.isActive == true) return
        patience = viewModelScope.launch {
            delay(PATIENCE_MS)
            revealed.value = true
        }
    }

    private fun render(inputs: Inputs, revealed: Boolean): TodayUiState {
        val today = loadable(inputs.today, inputs.todayError, refreshing = inputs.pulling)
        val instant = clock.instant()
        val day =
            when (val loaded = loadable(inputs.day, inputs.dayError)) {
                is Loadable.Content -> loaded.copy(value = loaded.value.live(instant))
                else -> loaded
            }
        val ready = revealed || today is Loadable.Failed || (today !is Loadable.Loading && day !is Loadable.Loading)
        val now = today()
        val stale =
            inputs.today?.let { cached ->
                // A storage error shows the server's answer from memory: nothing on screen is out of date.
                val error =
                    (cached.refreshError ?: inputs.todayError)?.takeUnless {
                        it is AppError.SignedOut || it is AppError.Storage
                    }
                val earlier = cached.fetchedAt.atZone(clock.zone).toLocalDate() != now
                val reason =
                    when {
                        error is AppError.Network -> StaleReason.Offline
                        error != null -> StaleReason.NotUpdated
                        earlier -> StaleReason.Earlier
                        else -> null
                    }
                reason?.let { Staleness(cached.fetchedAt, it, clock.zone) }
            }
        return TodayUiState(
            today = if (ready) today else Loadable.Loading,
            day = if (ready) day else Loadable.Loading,
            trends = if (ready) inputs.trends else Loadable.Loading,
            week = inputs.week,
            fitness = inputs.fitness,
            cards = inputs.cards,
            date = inputs.date,
            calendarDay = now,
            isToday = inputs.date == now,
            stale = stale.takeIf { ready },
        )
    }

    private data class Inputs(
        val today: Cached<Today>?,
        val todayError: AppError?,
        val date: LocalDate,
        val day: Cached<Day>?,
        val dayError: AppError?,
        val pulling: Boolean,
        val trends: Loadable<DayTrends> = Loadable.Loading,
        val week: YourWeek? = null,
        val fitness: FitnessReading? = null,
        val cards: CardsState = CardsState(),
    )

    internal companion object {
        const val PATIENCE_MS = 2_000L
        /** The day draws from everything but the crews, the library and the reports. */
        val SHOWN = DataScope.entries - setOf(DataScope.Crews, DataScope.Knowledge, DataScope.Reports)
        const val STOP_TIMEOUT_MS = 5_000L
        const val CHECK_IN = "check_in"
        const val SELECTED_DAY = "selected-day"
        const val MINUTE_MS = 60_000L
    }
}

/**
 * A running fast and, on today, the timeline's now worked out from the app clock rather than when the day was fetched.
 */
private fun Day.live(instant: Instant): Day =
    copy(fast = fast?.at(instant), now = if (isToday) maxOf(now, instant) else now)

private fun <T> loadable(cached: Cached<T>?, error: AppError?, refreshing: Boolean = false): Loadable<T> =
    when {
        cached != null -> Loadable.Content(cached.value, refreshing = refreshing)
        error != null -> Loadable.Failed(error)
        else -> Loadable.Loading
    }
