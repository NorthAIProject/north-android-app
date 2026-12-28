package com.fernandocorreia.khepri.feature.friends.ui.awards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.LivePage
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.friends.domain.model.Award
import com.fernandocorreia.khepri.feature.friends.domain.model.PersonAwards
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadPersonAwards
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/** [name] heads the page before anything loads; [opened] is the award shown large over the list. */
data class PersonAwardsUiState(
    val name: String,
    val zone: ZoneId,
    val page: PageState<PersonAwards> = PageState(),
    val opened: Award? = null,
)

sealed interface PersonAwardsEvent {
    data class Open(val award: Award) : PersonAwardsEvent

    data object CloseAward : PersonAwardsEvent

    data object Refresh : PersonAwardsEvent

    data object Back : PersonAwardsEvent
}

/** iOS `ProfileAwardsScreen`, read by handle rather than handed over. */
@HiltViewModel(assistedFactory = PersonAwardsViewModel.Factory::class)
class PersonAwardsViewModel
@AssistedInject
constructor(
    @Assisted private val route: Route.ProfileAwards,
    load: LoadPersonAwards,
    private val navigator: Navigator,
    clock: Clock,
) : ViewModel() {
    private val page = LivePage(clock, viewModelScope) { load(route.handle) }
    private val own = MutableStateFlow(PersonAwardsUiState(route.name, clock.zone))
    val state: StateFlow<PersonAwardsUiState> =
        combine(own, page.state) { own, page -> own.copy(page = page) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), own.value)

    fun onEvent(event: PersonAwardsEvent) {
        when (event) {
            is PersonAwardsEvent.Open -> own.update { it.copy(opened = event.award) }
            PersonAwardsEvent.CloseAward -> own.update { it.copy(opened = null) }
            PersonAwardsEvent.Refresh -> page.refresh()
            PersonAwardsEvent.Back -> navigator.close(route)
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(route: Route.ProfileAwards): PersonAwardsViewModel
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
