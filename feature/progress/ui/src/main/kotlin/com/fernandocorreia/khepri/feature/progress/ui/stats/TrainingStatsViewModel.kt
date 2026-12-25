package com.fernandocorreia.khepri.feature.progress.ui.stats

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.feature.progress.domain.model.MonthSteps
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsRange
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadBodyStats
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadMonthlyChanges
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadPlanAdherence
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadStrengthStats
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadTrainingBalance
import com.fernandocorreia.khepri.feature.progress.domain.usecase.StepMonth
import com.fernandocorreia.khepri.feature.progress.ui.block.BlockLoader
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

/** iOS `TrainingStatsStore` with the Body page's trend: five parts that load side by side, each on its own. */
@HiltViewModel
class TrainingStatsViewModel
@Inject
constructor(
    loadChanges: LoadMonthlyChanges,
    loadPlan: LoadPlanAdherence,
    loadStrength: LoadStrengthStats,
    loadBalance: LoadTrainingBalance,
    loadBody: LoadBodyStats,
    private val stepMonth: StepMonth,
    private val navigator: Navigator,
    bus: DataChangeBus,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val askedMonth = MutableStateFlow(saved.get<String>(MONTH)?.let(YearMonth::parse))
    private val pickedWeek = MutableStateFlow(saved.get<String>(WEEK)?.let(LocalDate::parse))
    private val pulling = MutableStateFlow(false)

    private val changes = BlockLoader(viewModelScope) { loadChanges(askedMonth.value) }
    private val plan = BlockLoader(viewModelScope) { loadPlan() }
    private val strength = BlockLoader(viewModelScope) { loadStrength(WINDOW) }
    private val balance = BlockLoader(viewModelScope) { loadBalance() }
    private val body = BlockLoader(viewModelScope) { loadBody(WINDOW) }

    val state: StateFlow<TrainingStatsUiState> =
        combine(
                combine(changes.state, plan.state, strength.state, balance.state, body.state) { a, b, c, d, e ->
                    TrainingStatsUiState(changes = a, plan = b, strength = c, balance = d, body = e)
                },
                askedMonth,
                pickedWeek,
                pulling,
            ) { blocks, asked, week, pulling ->
                val month = asked ?: blocks.changes.value?.month
                blocks.copy(month = month, steps = month?.let(stepMonth::invoke), pickedWeek = week, pulling = pulling)
            }
            .onStart { loadAll() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), TrainingStatsUiState())

    init {
        // Sets and sessions, weigh-ins, and the units the server's sentences are written in.
        viewModelScope.launch {
            bus.reloads(DataScope.Training, DataScope.Day, DataScope.Profile).collect { loadAll(restart = true) }
        }
    }

    fun onEvent(event: TrainingStatsEvent) {
        when (event) {
            TrainingStatsEvent.Reload -> loadAll()
            TrainingStatsEvent.Refresh -> pull()
            is TrainingStatsEvent.Retry -> loader(event.part).reload()
            TrainingStatsEvent.PreviousMonth -> step { it.previous }
            TrainingStatsEvent.NextMonth -> step { it.next }
            is TrainingStatsEvent.ShowWeek -> {
                saved[WEEK] = event.weekStart.toString()
                pickedWeek.value = event.weekStart
            }
            TrainingStatsEvent.Back -> navigator.close(Route.TrainingStats)
            is TrainingStatsEvent.OpenLift -> navigator.push(Route.LiftStats(event.key, event.name))
        }
    }

    private fun loader(part: StatsPart): BlockLoader<*> =
        when (part) {
            StatsPart.Changes -> changes
            StatsPart.Plan -> plan
            StatsPart.Strength -> strength
            StatsPart.Balance -> balance
            StatsPart.Body -> body
        }

    private fun loadAll(restart: Boolean = false) = StatsPart.entries.map { loader(it).load(restart) }

    private fun pull() {
        if (pulling.value) return
        pulling.value = true
        viewModelScope.launch {
            loadAll().joinAll()
            pulling.value = false
        }
    }

    /** Another month's changes are no stand-in for the one asked for, so the block starts over. */
    private fun step(to: (MonthSteps) -> YearMonth?) {
        val shown = askedMonth.value ?: changes.state.value.value?.month ?: return
        val month = to(stepMonth(shown)) ?: return
        saved[MONTH] = month.toString()
        askedMonth.value = month
        changes.reload()
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val MONTH = "stats-month"
        const val WEEK = "stats-week"

        /** The window behind the lines on the strength rows (as iOS), the weight trend and the measurements. */
        val WINDOW = StatsRange.Quarter
    }
}
