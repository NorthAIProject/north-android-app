package com.fernandocorreia.khepri.feature.training.ui.activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.feature.training.domain.model.ActivityHistory
import com.fernandocorreia.khepri.feature.training.domain.usecase.ObserveActivity
import com.fernandocorreia.khepri.feature.training.domain.usecase.RefreshActivity
import com.fernandocorreia.khepri.feature.training.ui.components.LoadedPage
import com.fernandocorreia.khepri.feature.training.ui.components.PageState
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed interface HistoryEvent {
    data object Log : HistoryEvent

    data object Refresh : HistoryEvent

    data object Back : HistoryEvent
}

/** iOS `ActivityHistoryScreen`: what was timed or logged lately. */
@HiltViewModel
class HistoryViewModel
@Inject
constructor(
    observe: ObserveActivity,
    refresh: RefreshActivity,
    private val navigator: Navigator,
    clock: Clock,
    bus: DataChangeBus,
) : ViewModel() {
    private val page = LoadedPage(observe(), { refresh() }, clock, viewModelScope)
    val state: StateFlow<PageState<ActivityHistory>> = page.state
    val zone: ZoneId = clock.zone

    init {
        viewModelScope.launch { bus.reloads(DataScope.Training).collect { page.reload() } }
    }

    fun onEvent(event: HistoryEvent) {
        when (event) {
            HistoryEvent.Log -> navigator.push(Sheet.LogActivity)
            HistoryEvent.Refresh -> page.refresh()
            HistoryEvent.Back -> navigator.close(Route.ActivityHistory)
        }
    }
}
