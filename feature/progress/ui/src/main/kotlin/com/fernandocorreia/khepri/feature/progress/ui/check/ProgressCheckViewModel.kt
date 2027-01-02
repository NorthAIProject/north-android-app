package com.fernandocorreia.khepri.feature.progress.ui.check

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.AccountUnits
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.LoadedPage
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.progress.domain.model.Cadence
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressCheck
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressChecks
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.domain.usecase.CompareProgressChecks
import com.fernandocorreia.khepri.feature.progress.domain.usecase.DeleteCheckPhotos
import com.fernandocorreia.khepri.feature.progress.domain.usecase.DeleteProgressCheck
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadPhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadProgressChecks
import com.fernandocorreia.khepri.feature.progress.domain.usecase.SetCheckReminder
import com.fernandocorreia.khepri.feature.progress.ui.page.STOP_TIMEOUT_MS
import com.fernandocorreia.khepri.feature.progress.ui.page.know
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the page can do to the checks. */
class CheckActions
@Inject
constructor(
    val compare: CompareProgressChecks,
    val delete: DeleteProgressCheck,
    val remind: SetCheckReminder,
    val deletePhotos: DeleteCheckPhotos,
)

/** iOS `ProgressCheckScreen`. A check saved or deleted anywhere has it read again. */
@HiltViewModel
class ProgressCheckViewModel
@Inject
constructor(
    private val load: LoadProgressChecks,
    private val loadReader: LoadPhotoReader,
    private val actions: CheckActions,
    private val kept: KeptPhotos,
    private val units: AccountUnits,
    private val navigator: Navigator,
    private val clock: Clock,
    bus: DataChangeBus,
) : ViewModel() {
    private val held = MutableStateFlow<Cached<ProgressChecks>?>(null)

    /** Grows with each change: a read that began before one is out of date, and another follows it. */
    private var changes = 0

    /** A comparison was made, and waits to be read. */
    private var isCompared = false
    private val page = LoadedPage(held, ::read, clock, viewModelScope)
    private val photos = ShownPhotos(kept, FrameSize.Thumbnail, viewModelScope)
    private val own = MutableStateFlow(ProgressCheckUiState())
    val state: StateFlow<ProgressCheckUiState> =
        combine(own, page.state, photos.photos, photos.gate, units.imperial) { own, page, photos, gate, imperial ->
                val units = if (imperial == true) StatsUnits.Imperial else StatsUnits.Metric
                own.copy(page = page, photos = photos, gate = gate, units = units)
            }
            .onStart { viewModelScope.launch { units.know() } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ProgressCheckUiState())

    init {
        viewModelScope.launch { bus.reloads(DataScope.Profile).collect { readAgain() } }
    }

    fun onEvent(event: ProgressCheckEvent) {
        when (event) {
            ProgressCheckEvent.New -> navigator.push(Sheet.NewProgressCheck)
            is ProgressCheckEvent.Open -> navigator.push(Route.ProgressCheckResult(event.id))
            ProgressCheckEvent.Trends -> navigator.push(Route.ProgressTrends)
            ProgressCheckEvent.Compare -> compare()
            is ProgressCheckEvent.Remind -> remind(event.cadence)
            is ProgressCheckEvent.Show -> own.update { it.copy(overlay = event.overlay) }
            is ProgressCheckEvent.Delete -> replace(CheckPart.Check(event.id)) { actions.delete(event.id) }
            is ProgressCheckEvent.Seen -> photos.ask(event.check.photos.values)
            is ProgressCheckEvent.Unlocked -> photos.answered(event.done)
            is ProgressCheckEvent.SwitchLock -> viewModelScope.launch { kept.lock.switch(event.on) }
            ProgressCheckEvent.Wipe -> replace(CheckPart.Photos) { actions.deletePhotos() }
            ProgressCheckEvent.Refresh -> {
                own.update { it.copy(refusal = null) }
                page.refresh()
            }
            ProgressCheckEvent.Back -> navigator.pop()
        }
    }

    private fun readAgain() {
        changes++
        page.reload()
    }

    private suspend fun read(): Outcome<Unit> {
        val before = changes
        readReader()
        val answer = load()
        if (before != changes) return Outcome.Ok(Unit)
        if (isCompared) {
            isCompared = false
            settle(CheckPart.Comparison)
        }
        return when (answer) {
            is Outcome.Ok -> {
                show(answer.value)
                Outcome.Ok(Unit)
            }
            is Outcome.Err -> answer
        }
    }

    /** Beside the checks, which do not wait for it. Without an answer the last one stands. */
    private fun readReader() {
        viewModelScope.launch {
            val answer = loadReader()
            if (answer is Outcome.Ok) own.update { it.copy(reader = answer.value) }
        }
    }

    private fun show(checks: ProgressChecks) {
        held.value = Cached(checks, clock.instant())
        photos.refresh(checks.checks.flatMap { it.photos.values })
    }

    /** The button waits until what was made is on screen. */
    private fun compare() =
        change(CheckPart.Comparison, { actions.compare() }) {
            isCompared = true
            readAgain()
        }

    private fun remind(cadence: Cadence?) {
        own.update { it.copy(overlay = null) }
        val checks = held.value?.value ?: return
        if (cadence == checks.reminder.cadence) return
        change(CheckPart.Reminder, { actions.remind(cadence) }) { reminder ->
            held.update { it?.copy(value = it.value.copy(reminder = reminder)) }
            settle(CheckPart.Reminder)
            readAgain()
        }
    }

    /** Deletes something, and shows what the server says is left. */
    private fun replace(part: CheckPart, ask: suspend () -> Outcome<ProgressChecks>) {
        own.update { it.copy(overlay = null) }
        change(part, ask) { left ->
            show(left.withOlder(held.value?.value?.checks.orEmpty(), part))
            settle(part)
        }
    }

    /** Asks for one thing to be changed, unless it is being changed already. A refusal shows where it was asked. */
    private fun <T> change(part: CheckPart, ask: suspend () -> Outcome<T>, onDone: (T) -> Unit) {
        if (part in own.value.pending) return
        own.update { it.copy(pending = it.pending + part, refusal = null) }
        viewModelScope.launch {
            when (val answer = ask()) {
                is Outcome.Ok -> onDone(answer.value)
                is Outcome.Err -> {
                    settle(part, answer.error)
                    // The page may be behind what is there: a check deleted on another phone.
                    if (answer.error !is AppError.Network) readAgain()
                }
            }
        }
    }

    private fun settle(part: CheckPart, error: AppError? = null) = own.update {
        val refusal = error?.shown()?.let { shown -> CheckRefusal(part, shown) }
        it.copy(pending = it.pending - part, refusal = refusal ?: it.refusal)
    }
}

/** A deletion answers with the last dozen checks. The [known] ones before those stay, without what [part] says went. */
private fun ProgressChecks.withOlder(known: List<ProgressCheck>, part: CheckPart): ProgressChecks {
    val last = checks.lastOrNull() ?: return this
    val older = known.takeLastWhile { it.id != last.id }.takeIf { it.size < known.size }.orEmpty()
    return copy(
        checks =
            checks +
                older
                    .filter { part != CheckPart.Check(it.id) }
                    .map { if (part == CheckPart.Photos) it.copy(photos = emptyMap()) else it }
    )
}
