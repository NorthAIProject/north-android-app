package com.fernandocorreia.khepri.feature.progress.ui.areas

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.feature.progress.domain.model.AreasByWeek
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadAreasByWeek
import com.fernandocorreia.khepri.feature.progress.ui.page.AnswerPage
import com.fernandocorreia.khepri.feature.progress.ui.page.PageEvent
import com.fernandocorreia.khepri.feature.progress.ui.page.PageUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

/** iOS `AreasScreen`: each area's score week by week. */
@HiltViewModel
class AreasByWeekViewModel @Inject constructor(loadAreas: LoadAreasByWeek, navigator: Navigator, bus: DataChangeBus) :
    ViewModel() {
    private val page = AnswerPage(viewModelScope, bus, navigator, Route.InsightsAreas) { loadAreas() }

    val state: StateFlow<PageUiState<AreasByWeek>> = page.state

    fun onEvent(event: PageEvent) = page.onEvent(event)
}
