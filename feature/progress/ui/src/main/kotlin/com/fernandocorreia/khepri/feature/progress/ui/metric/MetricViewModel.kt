package com.fernandocorreia.khepri.feature.progress.ui.metric

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.feature.progress.domain.model.MetricDetail
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadMetric
import com.fernandocorreia.khepri.feature.progress.ui.page.AnswerPage
import com.fernandocorreia.khepri.feature.progress.ui.page.PageEvent
import com.fernandocorreia.khepri.feature.progress.ui.page.PageUiState
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow

/** iOS `MetricDetailView`: one metric over the window its row was in. */
@HiltViewModel(assistedFactory = MetricViewModel.Factory::class)
class MetricViewModel
@AssistedInject
constructor(@Assisted route: Route.InsightMetric, loadMetric: LoadMetric, navigator: Navigator, bus: DataChangeBus) :
    ViewModel() {
    private val page = AnswerPage(viewModelScope, bus, navigator, route) { loadMetric(route.key, route.range) }

    val state: StateFlow<PageUiState<MetricDetail>> = page.state

    fun onEvent(event: PageEvent) = page.onEvent(event)

    @AssistedFactory
    interface Factory {
        fun create(route: Route.InsightMetric): MetricViewModel
    }
}
