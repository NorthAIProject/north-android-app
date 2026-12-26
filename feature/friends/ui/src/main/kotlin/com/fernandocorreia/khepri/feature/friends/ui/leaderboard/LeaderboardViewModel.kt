package com.fernandocorreia.khepri.feature.friends.ui.leaderboard

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.LivePage
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.friends.domain.model.Board
import com.fernandocorreia.khepri.feature.friends.domain.model.XpSummary
import com.fernandocorreia.khepri.feature.friends.domain.usecase.JoinBoard
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadBoard
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadOverview
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadXp
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the leaderboard reads. */
class LeaderboardReads
@Inject
constructor(internal val xp: LoadXp, internal val board: LoadBoard, internal val overview: LoadOverview)

/** iOS `LeaderboardScreen`. */
@HiltViewModel
class LeaderboardViewModel
@Inject
constructor(
    private val reads: LeaderboardReads,
    private val join: JoinBoard,
    private val navigator: Navigator,
    clock: Clock,
    bus: DataChangeBus,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val own =
        MutableStateFlow(LeaderboardUiState(selected = Board.entries.find { it.name == saved[BOARD] } ?: Board.XpWeek))
    private val page = LivePage(clock, viewModelScope, ::read)

    /** The newest read asked for of each board; an older one that answers after it is dropped. */
    private val asked = mutableMapOf<Board, Int>()
    val state: StateFlow<LeaderboardUiState> =
        combine(own, page.state) { own, page -> own.copy(page = page) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), own.value)

    init {
        viewModelScope.launch { bus.reloads(DataScope.Social).collect { page.reload() } }
    }

    fun onEvent(event: LeaderboardEvent) {
        when (event) {
            is LeaderboardEvent.Pick -> pick(event.board)
            LeaderboardEvent.Join -> join()
            LeaderboardEvent.Refresh -> page.refresh()
            LeaderboardEvent.Back -> navigator.close(Route.Leaderboard)
        }
    }

    private fun pick(board: Board) {
        saved[BOARD] = board.name
        own.update { it.copy(selected = board, joinError = null) }
        viewModelScope.launch { readBoard(board) }
    }

    private suspend fun read(): Outcome<XpSummary> = coroutineScope {
        val board = async { readBoard(own.value.selected) }
        reads.xp().also { board.await() }
    }

    private suspend fun readBoard(board: Board) {
        val turn = asked.getOrDefault(board, 0) + 1
        asked[board] = turn
        val answer = reads.board(board)
        if (asked[board] != turn) return
        when (answer) {
            is Outcome.Ok -> {
                own.update { it.copy(boards = it.boards + (board to answer.value), errors = it.errors - board) }
                if (answer.value.entries.size <= 1) viewModelScope.launch { offerInvite() }
            }
            is Outcome.Err ->
                answer.error.shown()?.let { error ->
                    own.update { it.copy(errors = it.errors + (board to error)) }
                }
        }
    }

    /** Nothing says so when it fails: Friends has the link too. */
    private suspend fun offerInvite() {
        if (own.value.inviteUrl != null) return
        val url = (reads.overview() as? Outcome.Ok)?.value?.inviteUrl
        own.update { it.copy(inviteUrl = url) }
    }

    private fun join() {
        if (own.value.joining) return
        val board = own.value.selected
        own.update { it.copy(joining = true, joinError = null) }
        viewModelScope.launch {
            val answer = join(board)
            // Shown at once; the change is announced, so the board is read again too.
            if (answer is Outcome.Ok) own.update { it.joined(board) }
            val error = (answer as? Outcome.Err)?.error?.shown()
            own.update { it.copy(joining = false, joinError = error.takeIf { _ -> it.selected == board }) }
        }
    }

    private companion object {
        const val BOARD = "leaderboard-board"
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
