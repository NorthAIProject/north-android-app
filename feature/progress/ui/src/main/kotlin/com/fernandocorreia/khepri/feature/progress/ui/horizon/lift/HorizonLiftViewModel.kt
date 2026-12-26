package com.fernandocorreia.khepri.feature.progress.ui.horizon.lift

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.map
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftForecast
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadLiftForecast
import com.fernandocorreia.khepri.feature.progress.ui.page.AnswerPage
import com.fernandocorreia.khepri.feature.progress.ui.page.PageEvent
import com.fernandocorreia.khepri.feature.progress.ui.page.PageUiState
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.flow.StateFlow

/** [lift] as it was answered [today], the day its forecast counts from. */
@Immutable data class LiftAhead(val lift: LiftForecast, val today: LocalDate)

/** iOS `HorizonLiftDetailScreen`: one lift behind its forecast. */
@HiltViewModel(assistedFactory = HorizonLiftViewModel.Factory::class)
class HorizonLiftViewModel
@AssistedInject
constructor(
    @Assisted val route: Route.HorizonLift,
    loadLift: LoadLiftForecast,
    navigator: Navigator,
    bus: DataChangeBus,
    clock: Clock,
) : ViewModel() {
    private val page =
        AnswerPage(viewModelScope, bus, navigator, route) {
            loadLift(route.key).map { LiftAhead(it, LocalDate.now(clock)) }
        }

    val state: StateFlow<PageUiState<LiftAhead>> = page.state

    fun onEvent(event: PageEvent) = page.onEvent(event)

    @AssistedFactory
    interface Factory {
        fun create(route: Route.HorizonLift): HorizonLiftViewModel
    }
}
