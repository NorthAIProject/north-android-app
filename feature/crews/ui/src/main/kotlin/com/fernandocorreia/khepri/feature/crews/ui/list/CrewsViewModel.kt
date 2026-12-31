package com.fernandocorreia.khepri.feature.crews.ui.list

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.LivePage
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.crews.domain.model.Crew
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewName
import com.fernandocorreia.khepri.feature.crews.domain.usecase.CreateCrew
import com.fernandocorreia.khepri.feature.crews.domain.usecase.LoadCrews
import com.fernandocorreia.khepri.feature.crews.ui.components.named
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The crew being named, in its dialog. */
data class NewCrew(val name: String = "", val creating: Boolean = false, val error: AppError? = null) {
    val canCreate: Boolean
        get() = name.isNotBlank() && !creating
}

data class CrewsUiState(val page: PageState<List<Crew>> = PageState(), val naming: NewCrew? = null)

sealed interface CrewsEvent {
    data class Open(val crew: Crew) : CrewsEvent

    data object New : CrewsEvent

    data class Name(val text: String) : CrewsEvent

    data object Create : CrewsEvent

    data object CloseNew : CrewsEvent

    data object Refresh : CrewsEvent

    data object Back : CrewsEvent
}

/** iOS `CrewsScreen`. The name being typed survives process death. */
@HiltViewModel
class CrewsViewModel
@Inject
constructor(
    load: LoadCrews,
    private val create: CreateCrew,
    private val navigator: Navigator,
    private val saved: SavedStateHandle,
    clock: Clock,
    bus: DataChangeBus,
) : ViewModel() {
    private val page = LivePage(clock, viewModelScope) { load() }
    private val naming = MutableStateFlow(saved.get<String>(NAME)?.let { NewCrew(it) })
    val state: StateFlow<CrewsUiState> =
        combine(page.state, naming, ::CrewsUiState)
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                CrewsUiState(naming = naming.value),
            )

    init {
        viewModelScope.launch { bus.reloads(DataScope.Crews).collect { page.reload() } }
    }

    fun onEvent(event: CrewsEvent) {
        when (event) {
            is CrewsEvent.Open -> open(event.crew)
            CrewsEvent.New -> name(NewCrew())
            is CrewsEvent.Name -> if (isEditable()) name(NewCrew(CrewName.capped(event.text)))
            CrewsEvent.Create -> naming.value?.takeIf(NewCrew::canCreate)?.let(::create)
            CrewsEvent.CloseNew -> if (isEditable()) name(null)
            CrewsEvent.Refresh -> page.refresh()
            CrewsEvent.Back -> navigator.close(Route.Section("crews"))
        }
    }

    /** Through the planner, so a second tap finds the space the first one opened. */
    private fun open(crew: Crew) = navigator.open(AppDestination.CrewChannel(crew.id, null, crew.name))

    private fun isEditable() = naming.value?.creating == false

    private fun name(new: NewCrew?) {
        saved[NAME] = new?.name
        naming.value = new
    }

    private fun create(new: NewCrew) {
        naming.value = new.copy(creating = true, error = null)
        viewModelScope.launch {
            when (val answer = create(new.name)) {
                is Outcome.Ok -> {
                    name(null)
                    open(answer.value)
                }
                is Outcome.Err -> {
                    naming.update { it?.copy(creating = false, error = answer.error.shown()?.named()) }
                    // It may have been made and only the answer lost: the list then shows it.
                    page.reload()
                }
            }
        }
    }

    private companion object {
        const val NAME = "new-crew-name"
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
