package com.fernandocorreia.khepri.feature.progress.ui.insights

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadHealthMetrics
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadInsightsSummary
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadRecovery
import com.fernandocorreia.khepri.feature.progress.ui.block.BlockLoader
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

/** iOS `InsightsStore`: every area over one window, today's recovery and the health metrics, each its own request. */
@HiltViewModel
class InsightsViewModel
@Inject
constructor(
    loadSummary: LoadInsightsSummary,
    loadHealth: LoadHealthMetrics,
    loadRecovery: LoadRecovery,
    private val navigator: Navigator,
    bus: DataChangeBus,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val screen =
        MutableStateFlow(InsightsUiState(range = saved.get<String>(RANGE) ?: InsightsUiState.DEFAULT_RANGE))
    private val summary =
        BlockLoader(viewModelScope) {
            loadSummary(screen.value.range).also { answer ->
                if (answer is Outcome.Ok) screen.update { it.copy(windows = answer.value.range.options) }
            }
        }
    private val health = BlockLoader(viewModelScope) { loadHealth() }
    private val recovery = BlockLoader(viewModelScope) { loadRecovery() }

    val state: StateFlow<InsightsUiState> =
        combine(screen, summary.state, health.state, recovery.state) { screen, summary, health, recovery ->
                screen.copy(summary = summary, health = health, recovery = recovery.value)
            }
            .onStart { loadAll() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), screen.value)

    init {
        // Every area is scored from what the other tabs log, in the units and language of the profile.
        viewModelScope.launch {
            bus.reloads(
                    DataScope.Day,
                    DataScope.Training,
                    DataScope.Nutrition,
                    DataScope.Goals,
                    DataScope.Journal,
                    DataScope.Profile,
                )
                .collect { loadAll(restart = true) }
        }
    }

    fun onEvent(event: InsightsEvent) {
        when (event) {
            InsightsEvent.Reload -> loadAll()
            InsightsEvent.Refresh -> pull()
            InsightsEvent.RetrySummary -> summary.reload()
            InsightsEvent.RetryHealth -> health.reload()
            is InsightsEvent.Choose -> screen.update { it.copy(isChoosing = event.open) }
            is InsightsEvent.PickRange -> pick(event.key)
            is InsightsEvent.Open -> navigator.push(event.route)
        }
    }

    private fun loadAll(restart: Boolean = false): List<Job> =
        listOf(summary.load(restart), health.load(restart), recovery.load(restart))

    private fun pull() {
        if (screen.value.pulling) return
        screen.update { it.copy(pulling = true) }
        viewModelScope.launch {
            loadAll().joinAll()
            screen.update { it.copy(pulling = false) }
        }
    }

    private fun pick(key: String) {
        val before = screen.value.range
        screen.update { it.copy(range = key, isChoosing = false) }
        if (key == before) return
        saved[RANGE] = key
        summary.replace()
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val RANGE = "insights-range"
    }
}
