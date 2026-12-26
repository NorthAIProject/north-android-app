package com.fernandocorreia.khepri.feature.progress.ui.goals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.LoadedPage
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.progress.domain.model.Goal
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadGoals
import com.fernandocorreia.khepri.feature.progress.ui.page.STOP_TIMEOUT_MS
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class GoalsUiState(val page: PageState<List<Goal>> = PageState())

sealed interface GoalsEvent {
    data class Open(val id: String) : GoalsEvent

    data object New : GoalsEvent

    data object Refresh : GoalsEvent

    data object Back : GoalsEvent
}

/** iOS `GoalsScreen`. It reloads when a goal changes anywhere, the coach's changes too. */
@HiltViewModel
class GoalsViewModel
@Inject
constructor(
    private val load: LoadGoals,
    private val navigator: Navigator,
    private val clock: Clock,
    bus: DataChangeBus,
) : ViewModel() {
    private val held = MutableStateFlow<Cached<List<Goal>>?>(null)
    private val page = LoadedPage(held, ::read, clock, viewModelScope)
    val state: StateFlow<GoalsUiState> =
        page.state
            .map(::GoalsUiState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), GoalsUiState())

    init {
        viewModelScope.launch { bus.reloads(DataScope.Goals).collect { page.reload() } }
    }

    fun onEvent(event: GoalsEvent) {
        when (event) {
            is GoalsEvent.Open -> navigator.push(Route.Goal(event.id))
            GoalsEvent.New -> navigator.push(Sheet.GoalForm())
            GoalsEvent.Refresh -> page.refresh()
            GoalsEvent.Back -> navigator.pop()
        }
    }

    private suspend fun read(): Outcome<Unit> =
        when (val answer = load()) {
            is Outcome.Ok -> {
                held.value = Cached(answer.value, clock.instant())
                Outcome.Ok(Unit)
            }
            is Outcome.Err -> answer
        }
}
