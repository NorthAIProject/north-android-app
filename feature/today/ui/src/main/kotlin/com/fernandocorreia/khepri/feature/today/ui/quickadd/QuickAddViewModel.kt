package com.fernandocorreia.khepri.feature.today.ui.quickadd

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.common.CaptureGateway
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.capture.CaptureDraft
import com.fernandocorreia.khepri.core.ui.capture.CaptureEvent
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.today.domain.model.Day
import com.fernandocorreia.khepri.feature.today.domain.model.DayEntry
import com.fernandocorreia.khepri.feature.today.domain.usecase.LogToDay
import com.fernandocorreia.khepri.feature.today.domain.usecase.ObserveDay
import com.fernandocorreia.khepri.feature.today.domain.usecase.RefreshDay
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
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
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch

/**
 * iOS `QuickAddSheet`: anything of the day in one or two taps. It stays open, so several things can go in at once.
 * Everything is logged for now, whatever day Today is showing, so the sheet reads today for itself: when it opens,
 * after each write, and again when midnight passes.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class QuickAddViewModel
@Inject
constructor(
    private val log: LogToDay,
    observeDay: ObserveDay,
    private val refreshDay: RefreshDay,
    bus: DataChangeBus,
    capture: CaptureGateway,
    private val navigator: Navigator,
    private val clock: Clock,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val mutable = MutableStateFlow(LocalDate.now(clock).let { QuickAddUiState(it, saved.form(it)) })
    private val sentence =
        CaptureDraft(capture, viewModelScope, typed = saved[SENTENCE] ?: "") { saved.remove<String>(SENTENCE) }
    private val added = Channel<Unit>(Channel.CONFLATED)

    /** Something went in: it is felt as well as shown. */
    val effects: Flow<Unit> = added.receiveAsFlow()

    /** The day on screen, read again each time it is watched. */
    private val day: Flow<Cached<Day>?> =
        mutable
            .map { it.today }
            .distinctUntilChanged()
            .onEach { viewModelScope.launch { refreshDay(it) } }
            .flatMapLatest(observeDay::invoke)
            .onEach(::show)

    private val minutes: Flow<Unit> = flow {
        while (true) {
            follow()
            emit(Unit)
            delay(MINUTE_MS - clock.millis() % MINUTE_MS)
        }
    }

    val state: StateFlow<QuickAddUiState> =
        combine(mutable, sentence.state, day, minutes) { own, capture, _, _ -> own.copy(capture = capture) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), mutable.value)

    init {
        viewModelScope.launch { bus.reloads(DataScope.Day).collect { refreshDay(mutable.value.today) } }
    }

    fun onEvent(event: QuickAddEvent) {
        // The day on screen is over: its screen time is not the new day's.
        if (follow() && event == QuickAddEvent.AddTyped(AddSection.ScreenTime)) return
        when (event) {
            is QuickAddEvent.Edit -> {
                change { with(event) }
                mutable.update { it.copy(picker = null) }
            }
            is QuickAddEvent.Show -> mutable.update { it.copy(picker = event.picker) }
            is QuickAddEvent.Add -> add(event.entry)
            is QuickAddEvent.AddTyped -> addTyped(event.section, mutable.value.form)
            is QuickAddEvent.Capture -> {
                if (event.event is CaptureEvent.Text) saved[SENTENCE] = event.event.text
                sentence.onEvent(event.event)
            }
            is QuickAddEvent.Open -> open(event.destination)
            QuickAddEvent.Done -> navigator.close(Sheet.QuickAdd)
        }
    }

    private fun show(day: Cached<Day>?) {
        mutable.update { own ->
            val known = day?.value?.takeIf { it.date == own.today }
            own.copy(
                trackers = day?.value?.milestones ?: own.trackers,
                screenSoFar = known?.let { it.vitals.screenMinutes ?: 0 },
            )
        }
    }

    /** Moves the sheet to the day it is by now. True when that is another one. */
    private fun follow(): Boolean {
        val today = LocalDate.now(clock)
        if (today == mutable.value.today) return false
        mutable.update { it.copy(today = today, screenSoFar = null) }
        change { copy(screenTime = null) }
        return true
    }

    /** The sheet closes first: the destination may be on another tab. */
    private fun open(destination: AppDestination) {
        navigator.close(Sheet.QuickAdd)
        navigator.open(destination)
    }

    private fun change(edit: QuickAddForm.() -> QuickAddForm) {
        val next = mutable.updateAndGet { it.copy(form = it.form.edit()) }
        saved.keep(next.form, next.today)
    }

    private fun addTyped(section: AddSection, form: QuickAddForm) {
        when (section) {
            AddSection.Water ->
                form.waterMl?.let { ml ->
                    add(DayEntry.Water(ml)) { if (water == form.water) copy(water = "") else this }
                }
            AddSection.Caffeine ->
                form.caffeineMg?.let { mg ->
                    add(DayEntry.CaffeineAmount(mg, form.drink.trim().ifEmpty { null })) {
                        if (caffeine == form.caffeine && drink == form.drink) copy(caffeine = "", drink = "") else this
                    }
                }
            AddSection.Supplements -> add(DayEntry.Supplement(form.supplement, form.count))
            AddSection.ScreenTime -> {
                val shown = mutable.value
                if (shown.canSaveScreenTime) add(DayEntry.ScreenTime(shown.screenTime))
            }
            AddSection.Trackers ->
                form.tracker
                    .trim()
                    .ifEmpty { null }
                    ?.let { name ->
                        add(DayEntry.NewTracker(name, form.lastDone ?: mutable.value.today)) {
                            if (tracker == form.tracker) copy(tracker = "", lastDone = null) else this
                        }
                    }
        }
    }

    /** What was typed goes with [cleared] once it is saved, not before: a refusal leaves it to try again. */
    private fun add(entry: DayEntry, cleared: QuickAddForm.() -> QuickAddForm = { this }) {
        val section = entry.section
        if (!mutable.value.canAdd(section)) return
        val label =
            (entry as? DayEntry.TrackerDone)?.let { done -> mutable.value.trackers.find { it.id == done.id }?.name }
        mutable.update { it.copy(notes = it.notes + (section to AddNote.Sending)) }
        viewModelScope.launch {
            when (val outcome = log(entry)) {
                is Outcome.Ok -> {
                    change(cleared)
                    note(section, AddNote.Logged(entry, label))
                    added.trySend(Unit)
                }
                is Outcome.Err -> {
                    note(section, outcome.error.shown()?.let(AddNote::Refused))
                    // A tracker deleted elsewhere: the list is read again without it.
                    if (outcome.error is AppError.NotFound) refreshDay(mutable.value.today)
                }
            }
        }
    }

    private fun note(section: AddSection, note: AddNote?) {
        mutable.update { it.copy(notes = if (note == null) it.notes - section else it.notes + (section to note)) }
    }

    private companion object {
        const val MINUTE_MS = 60_000L
        const val STOP_TIMEOUT_MS = 5_000L
        const val SENTENCE = "sentence"
    }
}
