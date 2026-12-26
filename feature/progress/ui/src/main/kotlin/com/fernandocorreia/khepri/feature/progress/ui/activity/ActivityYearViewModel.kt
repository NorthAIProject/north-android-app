package com.fernandocorreia.khepri.feature.progress.ui.activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.feature.progress.domain.model.ActivityYear
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadActivityYear
import com.fernandocorreia.khepri.feature.progress.ui.page.AnswerPage
import com.fernandocorreia.khepri.feature.progress.ui.page.PageEvent
import com.fernandocorreia.khepri.feature.progress.ui.page.PageUiState
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow

/** iOS `ActivityKindPage`: one activity over the last twelve months. */
@HiltViewModel(assistedFactory = ActivityYearViewModel.Factory::class)
class ActivityYearViewModel
@AssistedInject
constructor(@Assisted route: Route.ActivityYear, loadYear: LoadActivityYear, navigator: Navigator, bus: DataChangeBus) :
    ViewModel() {
    private val page = AnswerPage(viewModelScope, bus, navigator, route) { loadYear(route.name) }

    val state: StateFlow<PageUiState<ActivityYear>> = page.state

    fun onEvent(event: PageEvent) = page.onEvent(event)

    @AssistedFactory
    interface Factory {
        fun create(route: Route.ActivityYear): ActivityYearViewModel
    }
}
