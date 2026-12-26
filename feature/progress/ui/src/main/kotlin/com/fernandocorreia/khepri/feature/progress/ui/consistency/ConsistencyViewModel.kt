package com.fernandocorreia.khepri.feature.progress.ui.consistency

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.feature.progress.domain.model.Consistency
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadConsistency
import com.fernandocorreia.khepri.feature.progress.ui.page.AnswerPage
import com.fernandocorreia.khepri.feature.progress.ui.page.PageEvent
import com.fernandocorreia.khepri.feature.progress.ui.page.PageUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

/** iOS `ConsistencyPage`: how steadily somebody shows up. */
@HiltViewModel
class ConsistencyViewModel
@Inject
constructor(loadConsistency: LoadConsistency, navigator: Navigator, bus: DataChangeBus) : ViewModel() {
    private val page = AnswerPage(viewModelScope, bus, navigator, Route.Consistency) { loadConsistency() }

    val state: StateFlow<PageUiState<Consistency>> = page.state

    fun onEvent(event: PageEvent) = page.onEvent(event)
}
