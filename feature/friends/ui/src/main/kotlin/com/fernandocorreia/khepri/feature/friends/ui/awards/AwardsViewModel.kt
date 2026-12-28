package com.fernandocorreia.khepri.feature.friends.ui.awards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.LivePage
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.friends.domain.model.Award
import com.fernandocorreia.khepri.feature.friends.domain.model.AwardsPage
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadAwards
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [opened] is the award shown large over the list. */
data class AwardsUiState(
    val zone: ZoneId,
    val page: PageState<AwardsPage> = PageState(),
    val opened: Award? = null,
)

sealed interface AwardsEvent {
    data class Open(val award: Award) : AwardsEvent

    data object CloseAward : AwardsEvent

    data object Refresh : AwardsEvent

    data object Back : AwardsEvent
}

/** iOS `AwardsScreen`. */
@HiltViewModel
class AwardsViewModel
@Inject
constructor(load: LoadAwards, private val navigator: Navigator, clock: Clock, bus: DataChangeBus) : ViewModel() {
    private val page = LivePage(clock, viewModelScope) { load() }
    private val own = MutableStateFlow(AwardsUiState(clock.zone))
    val state: StateFlow<AwardsUiState> =
        combine(own, page.state) { own, page -> own.copy(page = page) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), own.value)

    init {
        // Whatever is written can earn a badge.
        viewModelScope.launch { bus.reloads(*DataScope.entries.toTypedArray()).collect { page.reload() } }
    }

    fun onEvent(event: AwardsEvent) {
        when (event) {
            is AwardsEvent.Open -> own.update { it.copy(opened = event.award) }
            AwardsEvent.CloseAward -> own.update { it.copy(opened = null) }
            AwardsEvent.Refresh -> page.refresh()
            AwardsEvent.Back -> navigator.close(Route.Section("awards"))
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
