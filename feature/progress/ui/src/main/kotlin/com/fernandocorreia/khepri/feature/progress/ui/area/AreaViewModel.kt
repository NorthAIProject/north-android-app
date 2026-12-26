package com.fernandocorreia.khepri.feature.progress.ui.area

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.AccountUnits
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.InsightsArea
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsRange
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadAreaPage
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadBodyStats
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadEatingHabits
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadLifting
import com.fernandocorreia.khepri.feature.progress.ui.block.BlockLoader
import com.fernandocorreia.khepri.feature.progress.ui.page.PageLoads
import com.fernandocorreia.khepri.feature.progress.ui.page.STOP_TIMEOUT_MS
import com.fernandocorreia.khepri.feature.progress.ui.page.know
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** iOS `InsightsDomainView`: one area in depth, and beside it the part of its page that loads on its own. */
@HiltViewModel(assistedFactory = AreaViewModel.Factory::class)
class AreaViewModel
@AssistedInject
constructor(
    @Assisted private val route: Route.InsightsPage,
    loadPage: LoadAreaPage,
    loadBody: LoadBodyStats,
    loadLifting: LoadLifting,
    loadEating: LoadEatingHabits,
    units: AccountUnits,
    private val navigator: Navigator,
    bus: DataChangeBus,
    clock: Clock,
) : ViewModel() {
    private val page = BlockLoader(viewModelScope) { loadPage(route.area, route.range) }
    private val trend = BlockLoader(viewModelScope) { loadBody(trendRange(route.range) ?: StatsRange.Quarter) }
    private val lifting = BlockLoader(viewModelScope) { loadLifting(route.range) }
    private val eating = BlockLoader(viewModelScope) { loadEating(route.range) }

    private val part: BlockLoader<*>? =
        when (route.area) {
            InsightsArea.Body -> trend
            InsightsArea.Training -> lifting
            InsightsArea.Nutrition -> eating
            else -> null
        }
    private val loads = PageLoads(viewModelScope, bus) { listOfNotNull(page, part) }
    private val start = AreaUiState(route.area, route.range, zone = clock.zone)

    val state: StateFlow<AreaUiState> =
        combine(
                combine(page.state, trend.state, lifting.state, eating.state) { page, trend, lifting, eating ->
                    start.copy(page = page, trend = trend, lifting = lifting, eating = eating)
                },
                loads.pulling,
                units.imperial,
            ) { state, pulling, imperial ->
                state.copy(
                    pulling = pulling,
                    units = if (imperial == true) StatsUnits.Imperial else StatsUnits.Metric,
                )
            }
            .onStart {
                loads.load()
                if (route.area == InsightsArea.Training) viewModelScope.launch { units.know() }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), start)

    fun onEvent(event: AreaEvent) {
        when (event) {
            AreaEvent.Reload -> loads.load()
            AreaEvent.Refresh -> loads.pull()
            AreaEvent.Retry -> page.reload()
            AreaEvent.RetryPart -> part?.reload()
            AreaEvent.Back -> navigator.close(route)
            is AreaEvent.Open -> navigator.push(event.route)
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(route: Route.InsightsPage): AreaViewModel
    }
}

/** The window of Insights the weight trend can follow; null for a day, which has no trend. */
internal fun trendRange(range: String): StatsRange? = StatsRange.entries.firstOrNull { it.name.equals(range, true) }
