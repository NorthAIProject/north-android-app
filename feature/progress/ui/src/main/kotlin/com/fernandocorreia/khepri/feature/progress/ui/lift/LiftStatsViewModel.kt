package com.fernandocorreia.khepri.feature.progress.ui.lift

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsRange
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadRepRecords
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadStrengthStats
import com.fernandocorreia.khepri.feature.progress.ui.block.BlockLoader
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

/** iOS `TrainingStatsLiftStore`: a lift's line over a chosen window, and its rep records once somebody opens them. */
@HiltViewModel(assistedFactory = LiftStatsViewModel.Factory::class)
class LiftStatsViewModel
@AssistedInject
constructor(
    @Assisted private val route: Route.LiftStats,
    loadStrength: LoadStrengthStats,
    loadRecords: LoadRepRecords,
    private val navigator: Navigator,
    bus: DataChangeBus,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val range =
        MutableStateFlow(StatsRange.entries.firstOrNull { it.name == saved.get<String>(RANGE) } ?: StatsRange.Quarter)
    private val recordsOpen = MutableStateFlow(saved.get<Boolean>(RECORDS) ?: false)
    private val pulling = MutableStateFlow(false)
    private val strength = BlockLoader(viewModelScope) { loadStrength(range.value) }
    private val records = BlockLoader(viewModelScope) { loadRecords(route.key) }

    val state: StateFlow<LiftStatsUiState> =
        combine(range, strength.state, recordsOpen, records.state, pulling) { range, strength, open, records, pulling ->
                LiftStatsUiState(route.key, route.name, range, strength, open, records, pulling, route.linksToHorizon)
            }
            .onStart { loadAll() }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                LiftStatsUiState(
                    route.key,
                    route.name,
                    range.value,
                    recordsOpen = recordsOpen.value,
                    linksToHorizon = route.linksToHorizon,
                ),
            )

    init {
        viewModelScope.launch {
            bus.reloads(DataScope.Training, DataScope.Profile).collect { loadAll(restart = true) }
        }
    }

    fun onEvent(event: LiftStatsEvent) {
        when (event) {
            LiftStatsEvent.Reload -> loadAll()
            LiftStatsEvent.Refresh -> pull()
            LiftStatsEvent.RetryStrength -> strength.reload()
            LiftStatsEvent.RetryRecords -> records.reload()
            is LiftStatsEvent.PickRange -> pick(event.range)
            LiftStatsEvent.ToggleRecords -> toggleRecords()
            LiftStatsEvent.OpenHorizon -> navigator.push(Route.HorizonLift(route.key, route.name, linksToStats = false))
            LiftStatsEvent.Back -> navigator.close(route)
        }
    }

    private fun loadAll(restart: Boolean = false): List<Job> =
        listOfNotNull(strength.load(restart), if (recordsOpen.value) records.load(restart) else null)

    private fun pull() {
        if (pulling.value) return
        pulling.value = true
        viewModelScope.launch {
            loadAll().joinAll()
            pulling.value = false
        }
    }

    /** Another window's line is no stand-in for this one's failure, so the block starts over. */
    private fun pick(picked: StatsRange) {
        if (picked == range.value) return
        saved[RANGE] = picked.name
        range.value = picked
        strength.reload()
    }

    /** Opened again after a failure, they are asked for again; what loaded once is kept. */
    private fun toggleRecords() {
        val open = !recordsOpen.value
        saved[RECORDS] = open
        recordsOpen.value = open
        if (open && records.state.value.value == null) records.reload()
    }

    @AssistedFactory
    interface Factory {
        fun create(route: Route.LiftStats): LiftStatsViewModel
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val RANGE = "lift-range"
        const val RECORDS = "lift-records-open"
    }
}
