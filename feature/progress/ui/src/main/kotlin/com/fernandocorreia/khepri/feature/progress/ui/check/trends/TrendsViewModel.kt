package com.fernandocorreia.khepri.feature.progress.ui.check.trends

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.AccountClock
import com.fernandocorreia.khepri.core.common.AccountUnits
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.LivePage
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyScan
import com.fernandocorreia.khepri.feature.progress.domain.model.NumberProblem
import com.fernandocorreia.khepri.feature.progress.domain.model.PoseState
import com.fernandocorreia.khepri.feature.progress.domain.model.ScanMethod
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.domain.model.TrendMetric
import com.fernandocorreia.khepri.feature.progress.domain.usecase.AddBodyScan
import com.fernandocorreia.khepri.feature.progress.domain.usecase.DeleteBodyScan
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadBodyScans
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadProgressChecks
import com.fernandocorreia.khepri.feature.progress.ui.page.STOP_TIMEOUT_MS
import com.fernandocorreia.khepri.feature.progress.ui.page.know
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the page reads and changes. */
class TrendsActions
@Inject
constructor(
    val checks: LoadProgressChecks,
    val scans: LoadBodyScans,
    val add: AddBodyScan,
    val delete: DeleteBodyScan,
)

/** How the checks' numbers move, and the person's scans beside them. What was typed of a scan survives the process. */
@HiltViewModel
class TrendsViewModel
@Inject
constructor(
    private val actions: TrendsActions,
    units: AccountUnits,
    private val navigator: Navigator,
    @AccountClock private val clock: Clock,
    bus: DataChangeBus,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val page = LivePage(clock, viewModelScope, ::read)
    private val own = MutableStateFlow(saved.trends(LocalDate.now(clock)))
    val state: StateFlow<TrendsUiState> =
        combine(own, page.state, units.imperial) { own, page, imperial ->
                val units = if (imperial == true) StatsUnits.Imperial else StatsUnits.Metric
                own.copy(today = LocalDate.now(clock), page = page, units = units)
            }
            .onStart { viewModelScope.launch { units.know() } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), own.value)

    init {
        viewModelScope.launch { bus.reloads(DataScope.Profile).collect { page.reload() } }
    }

    fun onEvent(event: TrendsEvent) {
        when (event) {
            is TrendsEvent.Show -> own.update { it.copy(overlay = event.overlay) }
            is TrendsEvent.Metric -> keep { copy(metric = event.metric) }
            is TrendsEvent.Standing -> keep { copy(pose = event.pose) }
            is TrendsEvent.Draft -> if (!own.value.isPending) keep { copy(draft = event.draft.copy(problem = null)) }
            TrendsEvent.AddScan -> add()
            is TrendsEvent.DeleteScan -> change { actions.delete(event.id) }
            TrendsEvent.Refresh -> page.refresh()
            TrendsEvent.Back -> navigator.close(Route.ProgressTrends)
        }
    }

    private suspend fun read(): Outcome<TrendsPage> = coroutineScope {
        val scans = async { actions.scans() }
        when (val checks = actions.checks.all()) {
            is Outcome.Err -> checks
            is Outcome.Ok -> Outcome.Ok(TrendsPage(checks.value.checks, (scans.await() as? Outcome.Ok)?.value))
        }
    }

    private fun keep(change: TrendsUiState.() -> TrendsUiState) {
        own.update { it.change().copy(overlay = null) }
        saved.keep(own.value)
    }

    private fun add() {
        val draft = own.value.draft
        val percent = draft.percent
        val problem =
            when (percent) {
                null -> NumberProblem.NotANumber
                in ScanDraft.LEAST..ScanDraft.MOST -> null
                else -> NumberProblem.OutOfBounds
            }
        if (percent == null || problem != null) return own.update { it.copy(draft = draft.copy(problem = problem)) }
        change(onDone = { keep { copy(draft = ScanDraft(method = draft.method)) } }) {
            actions.add(draft.scannedOn, draft.method, percent)
        }
    }

    /** One change to the scans at a time; the answer is all of them. */
    private fun change(onDone: () -> Unit = {}, ask: suspend () -> Outcome<List<BodyScan>>) {
        if (own.value.isPending) return
        own.update { it.copy(isPending = true, error = null, overlay = null) }
        viewModelScope.launch {
            val answer = ask()
            own.update { it.copy(isPending = false, error = (answer as? Outcome.Err)?.error?.shown()) }
            if (answer is Outcome.Ok) {
                page.edit { it.copy(scans = answer.value) }
                onDone()
            }
        }
    }
}

private const val METRIC = "trends-metric"
private const val POSE = "trends-pose"
private const val DATE = "trends-scan-date"
private const val METHOD = "trends-scan-method"
private const val TEXT = "trends-scan-text"

private fun SavedStateHandle.trends(today: LocalDate) =
    TrendsUiState(
        today,
        metric = get<String>(METRIC)?.let(TrendMetric::valueOf) ?: TrendMetric.BodyFat,
        pose = get<String>(POSE)?.let(PoseState::valueOf) ?: PoseState.Relaxed,
        draft =
            ScanDraft(
                scannedOn = get<String>(DATE)?.let(LocalDate::parse),
                method = get<String>(METHOD)?.let(ScanMethod::valueOf) ?: ScanMethod.Dexa,
                text = get<String>(TEXT).orEmpty(),
            ),
    )

private fun SavedStateHandle.keep(state: TrendsUiState) {
    set(METRIC, state.metric.name)
    set(POSE, state.pose.name)
    set(DATE, state.draft.scannedOn?.toString())
    set(METHOD, state.draft.method.name)
    set(TEXT, state.draft.text)
}
