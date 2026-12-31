package com.fernandocorreia.khepri.feature.crews.ui.join

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.isFinal
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.PendingLinks
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.crews.domain.model.Crew
import com.fernandocorreia.khepri.feature.crews.domain.usecase.JoinCrew
import com.fernandocorreia.khepri.feature.crews.domain.usecase.LookBehindLink
import com.fernandocorreia.khepri.feature.crews.ui.components.named
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [crew] is who asks, once known. With an [error] that is [isOver] nothing more can be done with the link. */
data class JoinCrewUiState(
    val crew: Crew? = null,
    val joining: Boolean = false,
    val error: AppError? = null,
    val isOver: Boolean = false,
)

sealed interface JoinCrewEvent {
    data object Join : JoinCrewEvent

    data object TryAgain : JoinCrewEvent

    data object Close : JoinCrewEvent
}

/**
 * Asks before joining the crew behind a link: its members see your day, and anybody can send a link. The code stays on
 * disk until this is answered, so that a killed app asks again. A crew you are in already opens without a question.
 */
@HiltViewModel(assistedFactory = JoinCrewViewModel.Factory::class)
class JoinCrewViewModel
@AssistedInject
constructor(
    @Assisted private val route: Sheet.JoinCrew,
    private val lookBehind: LookBehindLink,
    private val join: JoinCrew,
    private val links: PendingLinks,
    private val navigator: Navigator,
) : ViewModel() {
    private val own = MutableStateFlow(JoinCrewUiState())
    private var asking: Job? = null
    val state: StateFlow<JoinCrewUiState> =
        own.onStart { if (own.value.crew == null && !own.value.isOver) look() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), own.value)

    fun onEvent(event: JoinCrewEvent) {
        when (event) {
            JoinCrewEvent.Join -> if (own.value.crew != null && !own.value.isOver) join()
            JoinCrewEvent.TryAgain -> look()
            JoinCrewEvent.Close -> close()
        }
    }

    private fun look() =
        ask({ it.copy(error = null) }) {
            when (val answer = lookBehind(route.code)) {
                is Outcome.Ok ->
                    if (answer.value.isMember) enter(answer.value.crew)
                    else own.update { it.copy(crew = answer.value.crew) }
                is Outcome.Err -> refused(answer.error)
            }
        }

    private fun join() =
        ask({ it.copy(joining = true, error = null) }) {
            when (val answer = join(route.code)) {
                is Outcome.Ok -> enter(answer.value)
                is Outcome.Err -> refused(answer.error)
            }
        }

    private fun close() {
        if (own.value.joining) return
        // A look that comes back now must not open the crew after all.
        asking?.cancel()
        viewModelScope.launch {
            forget()
            navigator.close(route)
        }
    }

    private suspend fun enter(crew: Crew) {
        forget()
        navigator.close(route)
        navigator.open(AppDestination.CrewChannel(crew.id, null, crew.name))
    }

    private suspend fun refused(error: AppError) {
        if (error.isFinal) forget()
        own.update { it.copy(joining = false, error = error.shown()?.named(), isOver = error.isFinal) }
    }

    private suspend fun forget() = links.remove(AppDestination.CrewJoin(route.code))

    /** One question to the server at a time. [begin] shows at once, so that a Close right after a Join finds it. */
    private fun ask(begin: (JoinCrewUiState) -> JoinCrewUiState, question: suspend () -> Unit) {
        if (asking?.isActive == true) return
        own.update(begin)
        asking = viewModelScope.launch { question() }
    }

    @AssistedFactory
    interface Factory {
        fun create(route: Sheet.JoinCrew): JoinCrewViewModel
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
