package com.fernandocorreia.khepri.feature.today.ui.quickadd

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.CaptureGateway
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.capture.CaptureDraft
import com.fernandocorreia.khepri.core.ui.capture.CaptureEvent
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.today.domain.model.DayEntry
import com.fernandocorreia.khepri.feature.today.domain.usecase.LogToDay
import com.fernandocorreia.khepri.feature.today.domain.usecase.ObserveDay
import com.fernandocorreia.khepri.feature.today.domain.usecase.RefreshDay
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * iOS `QuickAddSheet`: anything of the day in one or two taps. It stays open, so several things can go in at once, and
 * each write has Today read again. Everything is logged for now, whatever day Today is showing.
 */
@HiltViewModel
class QuickAddViewModel
@Inject
constructor(
    private val log: LogToDay,
    observeDay: ObserveDay,
    private val refreshDay: RefreshDay,
    capture: CaptureGateway,
    private val navigator: Navigator,
    private val clock: Clock,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val opened = LocalDate.now(clock)
    private val mutable = MutableStateFlow(QuickAddUiState(opened, saved.form()))
    private val sentence =
        CaptureDraft(capture, viewModelScope, typed = saved[SENTENCE] ?: "") { saved.remove<String>(SENTENCE) }
    private val added = Channel<Unit>(Channel.CONFLATED)

    /** Something went in: it is felt as well as shown. */
    val effects: Flow<Unit> = added.receiveAsFlow()

    val state: StateFlow<QuickAddUiState> =
        combine(mutable, sentence.state, observeDay(opened)) { own, capture, day ->
                own.copy(
                    capture = capture,
                    trackers = day?.value?.milestones.orEmpty(),
                    screenSoFar = day?.value?.vitals?.screenMinutes ?: 0,
                )
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), mutable.value)

    fun onEvent(event: QuickAddEvent) {
        when (event) {
            is QuickAddEvent.Change -> change(event.form)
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

    /** The sheet closes first: the destination may be on another tab. */
    private fun open(destination: AppDestination) {
        navigator.close(Sheet.QuickAdd)
        navigator.open(destination)
    }

    private fun change(form: QuickAddForm) {
        saved.keep(form)
        mutable.update { it.copy(form = form) }
    }

    private fun addTyped(section: AddSection, form: QuickAddForm) {
        when (section) {
            AddSection.Water -> form.waterMl?.let { ml -> add(DayEntry.Water(ml)) { copy(water = "") } }
            AddSection.Caffeine ->
                form.caffeineMg?.let { mg ->
                    val name = form.drink.trim().ifEmpty { null }
                    add(DayEntry.CaffeineAmount(mg, name)) { copy(caffeine = "", drink = "") }
                }
            AddSection.Supplements -> add(DayEntry.Supplement(form.supplement, form.count))
            AddSection.ScreenTime -> add(DayEntry.ScreenTime(state.value.screenTime)) { copy(screenTime = null) }
            AddSection.Trackers ->
                form.tracker
                    .trim()
                    .ifEmpty { null }
                    ?.let { name ->
                        add(DayEntry.NewTracker(name, form.lastDone ?: opened)) { copy(tracker = "", lastDone = null) }
                    }
        }
    }

    /** What was typed goes with [cleared] once it is saved, not before: a refusal leaves it to try again. */
    private fun add(entry: DayEntry, cleared: QuickAddForm.() -> QuickAddForm = { this }) {
        val section = entry.section
        if (!mutable.value.canAdd(section)) return
        val label =
            (entry as? DayEntry.TrackerDone)?.let { done -> state.value.trackers.find { it.id == done.id }?.name }
        mutable.update { it.copy(notes = it.notes + (section to AddNote.Sending)) }
        viewModelScope.launch {
            when (val outcome = log(entry)) {
                is Outcome.Ok -> {
                    change(mutable.value.form.cleared())
                    note(section, AddNote.Logged(entry, label))
                    added.trySend(Unit)
                }
                is Outcome.Err -> {
                    note(section, outcome.error.shown()?.let(AddNote::Refused))
                    // A tracker deleted elsewhere: the list is read again without it.
                    if (outcome.error is AppError.NotFound) refreshDay(opened)
                }
            }
        }
    }

    private fun note(section: AddSection, note: AddNote?) {
        mutable.update { it.copy(notes = if (note == null) it.notes - section else it.notes + (section to note)) }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val SENTENCE = "sentence"
    }
}
