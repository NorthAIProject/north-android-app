package com.fernandocorreia.khepri.feature.today.ui.body

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.isNumberText
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.today.domain.model.BodyEntry
import com.fernandocorreia.khepri.feature.today.domain.model.Day
import com.fernandocorreia.khepri.feature.today.domain.usecase.LogBody
import com.fernandocorreia.khepri.feature.today.domain.usecase.ObserveDay
import com.fernandocorreia.khepri.feature.today.domain.usecase.RefreshDay
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch

/**
 * iOS `BodySheet`. Everything is saved for the server's today, whatever day Today is showing, so the sheet reads today
 * for itself: when it opens, after each write, and again when midnight passes.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class BodyViewModel
@Inject
constructor(
    private val log: LogBody,
    observeDay: ObserveDay,
    private val refreshDay: RefreshDay,
    bus: DataChangeBus,
    private val navigator: Navigator,
    private val clock: Clock,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val mutable = MutableStateFlow(saved.form(LocalDate.now(clock)))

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

    val state: StateFlow<BodyUiState> =
        combine(mutable, day, minutes) { own, _, _ -> own }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), mutable.value)

    init {
        viewModelScope.launch { bus.reloads(DataScope.Day).collect { refreshDay(mutable.value.today) } }
    }

    fun onEvent(event: BodyEvent) {
        follow()
        val now = mutable.value
        when (event) {
            BodyEvent.OpenMeasurements -> navigator.push(Route.BodyAndGoal)
            is BodyEvent.PickRegion -> mutable.update { it.copy(isPickingRegion = event.open) }
            is BodyEvent.Region -> change { copy(region = event.key, isPickingRegion = false) }
            is BodyEvent.Sore -> save(BodySection.Soreness, BodyEntry.Sore(now.region, event.severity))
            is BodyEvent.Clear -> save(BodySection.Soreness, BodyEntry.ClearSore(event.region))
            is BodyEvent.Target ->
                if (isNumberText(event.text)) {
                    change { copy(target = event.text, notes = notes.without(BodySection.Target)) }
                }
            BodyEvent.SaveTarget ->
                if (now.canSaveTarget) save(BodySection.Target, BodyEntry.TargetWeight(now.typedTarget?.oneDecimal()))
            is BodyEvent.Systolic ->
                change { copy(systolic = event.value, notes = notes.without(BodySection.Pressure)) }
            is BodyEvent.Diastolic ->
                change { copy(diastolic = event.value, notes = notes.without(BodySection.Pressure)) }
            BodyEvent.SavePressure ->
                if (now.canSavePressure) save(BodySection.Pressure, BodyEntry.Pressure(now.systolic, now.diastolic))
            BodyEvent.Done -> navigator.close(Sheet.Body)
        }
    }

    /** The day as it is read. A target that was saved is the server's from here on, and shows as it has it. */
    private fun show(day: Cached<Day>?) {
        change {
            val wasSaved = notes[BodySection.Target] == BodyNote.Saved
            copy(body = day?.value?.takeIf { it.date == today }?.body, target = target.takeUnless { wasSaved })
        }
    }

    /** Moves the sheet to the day it is by now. */
    private fun follow() {
        val today = LocalDate.now(clock)
        if (today == mutable.value.today) return
        mutable.update { it.copy(today = today, body = null, notes = it.notes.filterValues(BodyNote.Sending::equals)) }
    }

    private fun change(edit: BodyUiState.() -> BodyUiState) {
        saved.keep(mutable.updateAndGet { it.edit() })
    }

    private fun save(section: BodySection, entry: BodyEntry) {
        if (!mutable.value.canSave(section)) return
        note(section, BodyNote.Sending)
        viewModelScope.launch {
            val note =
                when (val outcome = log(entry)) {
                    is Outcome.Ok -> BodyNote.Saved
                    is Outcome.Err -> outcome.error.shown()?.let(BodyNote::Refused)
                }
            note(section, note)
        }
    }

    private fun note(section: BodySection, note: BodyNote?) {
        mutable.update { it.copy(notes = if (note == null) it.notes - section else it.notes + (section to note)) }
    }

    private companion object {
        const val MINUTE_MS = 60_000L
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

/** What was said of the last save no longer holds once the section is edited; a save under way does. */
private fun Map<BodySection, BodyNote>.without(section: BodySection) =
    if (this[section] == BodyNote.Sending) this else this - section

private fun Double.oneDecimal() = (this * TENTHS).roundToInt() / TENTHS

private const val TENTHS = 10.0
private const val REGION = "region"
private const val TARGET = "target"
private const val SYSTOLIC = "systolic"
private const val DIASTOLIC = "diastolic"

private fun SavedStateHandle.keep(state: BodyUiState) {
    this[REGION] = state.region
    this[TARGET] = state.target
    this[SYSTOLIC] = state.systolic
    this[DIASTOLIC] = state.diastolic
}

private fun SavedStateHandle.form(today: LocalDate): BodyUiState {
    val fresh = BodyUiState(today)
    return fresh.copy(
        region = this[REGION] ?: fresh.region,
        target = this[TARGET],
        systolic = this[SYSTOLIC] ?: fresh.systolic,
        diastolic = this[DIASTOLIC] ?: fresh.diastolic,
    )
}
