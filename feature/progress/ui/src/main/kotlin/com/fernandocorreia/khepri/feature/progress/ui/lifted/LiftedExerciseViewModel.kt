package com.fernandocorreia.khepri.feature.progress.ui.lifted

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.AccountUnits
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.map
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadLifting
import com.fernandocorreia.khepri.feature.progress.ui.page.AnswerPage
import com.fernandocorreia.khepri.feature.progress.ui.page.PageEvent
import com.fernandocorreia.khepri.feature.progress.ui.page.STOP_TIMEOUT_MS
import com.fernandocorreia.khepri.feature.progress.ui.page.know
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** iOS `LiftExerciseDetail`: one exercise over the window its row was in. */
@HiltViewModel(assistedFactory = LiftedExerciseViewModel.Factory::class)
class LiftedExerciseViewModel
@AssistedInject
constructor(
    @Assisted route: Route.LiftedExercise,
    loadLifting: LoadLifting,
    units: AccountUnits,
    navigator: Navigator,
    bus: DataChangeBus,
) : ViewModel() {
    private val page =
        AnswerPage(viewModelScope, bus, navigator, route) {
            loadLifting(route.range).map { lifting -> lifting.exercises.firstOrNull { it.key == route.key } }
        }

    val state: StateFlow<LiftedExerciseUiState> =
        combine(page.state, units.imperial) { page, imperial ->
                val read = if (imperial == true) StatsUnits.Imperial else StatsUnits.Metric
                LiftedExerciseUiState(route.name, page, read)
            }
            .onStart { viewModelScope.launch { units.know() } }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                LiftedExerciseUiState(route.name),
            )

    fun onEvent(event: PageEvent) = page.onEvent(event)

    @AssistedFactory
    interface Factory {
        fun create(route: Route.LiftedExercise): LiftedExerciseViewModel
    }
}
