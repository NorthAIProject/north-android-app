package com.fernandocorreia.khepri.feature.crews.ui.board

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.LivePage
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewBoard
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewMember
import com.fernandocorreia.khepri.feature.crews.domain.usecase.BlockMember
import com.fernandocorreia.khepri.feature.crews.domain.usecase.LoadCrewBoard
import com.fernandocorreia.khepri.feature.crews.domain.usecase.RemoveMember
import com.fernandocorreia.khepri.feature.crews.domain.usecase.SetChallenge
import com.fernandocorreia.khepri.feature.crews.ui.components.named
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What a crew's board changes. */
class BoardWrites
@Inject
constructor(
    internal val remove: RemoveMember,
    internal val block: BlockMember,
    internal val setChallenge: SetChallenge,
)

/** The Challenge half of a crew: everybody's week, and the way out (iOS `CrewBoardView`). */
@HiltViewModel(assistedFactory = CrewBoardViewModel.Factory::class)
class CrewBoardViewModel
@AssistedInject
constructor(
    @Assisted private val route: Route.CrewSpace,
    private val load: LoadCrewBoard,
    private val writes: BoardWrites,
    private val navigator: Navigator,
    clock: Clock,
    bus: DataChangeBus,
) : ViewModel() {
    private val page = LivePage(clock, viewModelScope, ::read)
    private val own = MutableStateFlow(CrewBoardUiState())
    val state: StateFlow<CrewBoardUiState> =
        combine(own, page.state) { own, page -> own.copy(page = page) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), own.value)

    /** You asked to leave. Also told while the board is not on screen, and stays true once you have left. */
    val leaving: StateFlow<Boolean> = own.map { it.leaving }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    init {
        viewModelScope.launch { bus.reloads(DataScope.Crews, DataScope.Social).collect { page.reload() } }
    }

    fun onEvent(event: CrewBoardEvent) {
        when (event) {
            is CrewBoardEvent.Remove -> remove(event.member)
            is CrewBoardEvent.AskToBlock -> own.update { it.copy(question = BoardQuestion.Block(event.member)) }
            CrewBoardEvent.AskToLeave -> own.update { it.copy(question = BoardQuestion.Leave) }
            CrewBoardEvent.No -> own.update { it.copy(question = null) }
            CrewBoardEvent.Yes -> answer()
            is CrewBoardEvent.Challenge -> edit(event.change)
            CrewBoardEvent.SetChallenge -> setChallenge()
            CrewBoardEvent.Refresh -> page.refresh()
        }
    }

    /** A crew you are not in does not exist. Having left it yourself is no news. */
    private suspend fun read(): Outcome<CrewBoard> {
        val answer = load(route.crewId)
        if ((answer as? Outcome.Err)?.error is AppError.NotFound) {
            if (own.value.leaving) navigator.close(route) else own.update { it.copy(isGone = true, question = null) }
        }
        return answer
    }

    private fun answer() {
        val question = own.value.question ?: return
        own.update { it.copy(question = null) }
        when (question) {
            is BoardQuestion.Block -> change(question.member) { writes.block(it.id) }
            BoardQuestion.Leave -> leave()
        }
    }

    private fun remove(member: CrewMember) =
        change(member) {
            writes.remove(route.crewId, it.id).also { answer ->
                if (answer is Outcome.Ok) page.edit { board -> board.without(member) }
            }
        }

    private fun change(member: CrewMember, write: suspend (CrewMember) -> Outcome<Unit>) {
        if (member.id in own.value.changing) return
        own.update { it.copy(changing = it.changing + member.id, refused = it.refused - member.id) }
        viewModelScope.launch {
            val error = write(member).refusal()
            own.update {
                it.copy(
                    changing = it.changing - member.id,
                    refused = if (error == null) it.refused else it.refused + (member.id to error),
                )
            }
        }
    }

    private fun leave() {
        val me = page.value?.me ?: return
        if (own.value.leaving) return
        own.update { it.copy(leaving = true, leaveError = null) }
        viewModelScope.launch {
            when (val answer = writes.remove(route.crewId, me.id)) {
                is Outcome.Ok -> navigator.close(route)
                is Outcome.Err -> {
                    own.update { it.copy(leaving = false) }
                    val error = answer.refusal()
                    own.update { it.copy(leaveError = error) }
                }
            }
        }
    }

    private fun edit(change: (ChallengeDraft) -> ChallengeDraft) {
        val board = page.value ?: return
        own.update {
            if (it.settingChallenge) it
            else it.copy(draft = change(it.draft ?: board.challenge.toDraft()), challengeError = null)
        }
    }

    private fun setChallenge() {
        val draft = own.value.draft ?: return
        if (own.value.settingChallenge) return
        own.update { it.copy(settingChallenge = true, challengeError = null) }
        viewModelScope.launch {
            val answer = writes.setChallenge(route.crewId, draft.challenge)
            if (answer is Outcome.Ok) page.edit { it.copy(challenge = draft.challenge) }
            val error = answer.refusal()
            own.update {
                it.copy(
                    settingChallenge = false,
                    draft = if (answer is Outcome.Ok) null else draft,
                    challengeError = error,
                )
            }
        }
    }

    /** Why a change was refused. The board is then read again: the crew may have changed, or closed to you. */
    private fun Outcome<Unit>.refusal(): AppError? =
        (this as? Outcome.Err)?.error?.let {
            page.reload()
            it.shown()?.named()
        }

    @AssistedFactory
    interface Factory {
        fun create(route: Route.CrewSpace): CrewBoardViewModel
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

private fun CrewBoard.without(member: CrewMember): CrewBoard {
    val left = members.filterNot { it.id == member.id }
    return copy(crew = crew.copy(members = left.size), members = left)
}
