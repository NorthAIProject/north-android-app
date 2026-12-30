package com.fernandocorreia.khepri.feature.progress.ui.fitness

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.FitnessReader
import com.fernandocorreia.khepri.core.common.FitnessReading
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.feature.progress.domain.model.FitnessBody
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadFitnessBody
import com.fernandocorreia.khepri.feature.progress.ui.block.BlockLoader
import com.fernandocorreia.khepri.feature.progress.ui.block.StatsBlock
import com.fernandocorreia.khepri.feature.progress.ui.page.PageLoads
import com.fernandocorreia.khepri.feature.progress.ui.page.STOP_TIMEOUT_MS
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

/** What the phone says and what the server says load beside each other, and neither waits for the other. */
@Immutable
data class FitnessUiState(
    val isAvailable: Boolean,
    /** The phone's day now: what was read earlier still counts from it. */
    val today: LocalDate,
    val movement: StatsBlock<FitnessReading> = StatsBlock(),
    val body: StatsBlock<FitnessBody> = StatsBlock(),
    val pulling: Boolean = false,
)

sealed interface FitnessEvent {
    /** The screen appeared, back from the weight say. */
    data object Reload : FitnessEvent

    /** Pulled to refresh. */
    data object Refresh : FitnessEvent

    data object RetryMovement : FitnessEvent

    data object RetryBody : FitnessEvent

    data object OpenHistory : FitnessEvent

    data object OpenBodyAndGoal : FitnessEvent

    data object Back : FitnessEvent
}

/** iOS `FitnessStore`. What was read from the phone is held here and nowhere else. */
@HiltViewModel
class FitnessViewModel
@Inject
constructor(
    private val reader: FitnessReader,
    loadBody: LoadFitnessBody,
    private val navigator: Navigator,
    bus: DataChangeBus,
) : ViewModel() {
    private val today = MutableStateFlow(reader.today)
    private val movement =
        BlockLoader(viewModelScope) {
            today.value = reader.today
            reader.read()
        }
    private val body = BlockLoader(viewModelScope) { loadBody() }
    private val loads =
        PageLoads(viewModelScope, bus) { if (reader.isAvailable) listOf(movement, body) else listOf(body) }

    val state: StateFlow<FitnessUiState> =
        combine(today, movement.state, body.state, loads.pulling) { today, movement, body, pulling ->
                FitnessUiState(reader.isAvailable, today, movement, body, pulling)
            }
            .onStart { loads.load() }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                FitnessUiState(reader.isAvailable, reader.today),
            )

    fun onEvent(event: FitnessEvent) {
        when (event) {
            FitnessEvent.Reload -> loads.load()
            FitnessEvent.Refresh -> loads.pull()
            FitnessEvent.RetryMovement -> movement.reload()
            FitnessEvent.RetryBody -> body.reload()
            FitnessEvent.OpenHistory -> navigator.push(Route.ActivityHistory)
            FitnessEvent.OpenBodyAndGoal -> navigator.push(Route.BodyAndGoal)
            FitnessEvent.Back -> navigator.close(Route.Fitness)
        }
    }
}
