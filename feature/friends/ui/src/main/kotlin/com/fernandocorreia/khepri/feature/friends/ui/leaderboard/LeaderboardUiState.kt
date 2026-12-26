package com.fernandocorreia.khepri.feature.friends.ui.leaderboard

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.friends.domain.model.Board
import com.fernandocorreia.khepri.feature.friends.domain.model.Leaderboard
import com.fernandocorreia.khepri.feature.friends.domain.model.XpSummary

data class LeaderboardUiState(
    val page: PageState<XpSummary> = PageState(),
    val selected: Board = Board.XpWeek,
    /** The boards read so far, each under its own name: a late answer never shows as another board. */
    val boards: Map<Board, Leaderboard> = emptyMap(),
    val errors: Map<Board, AppError> = emptyMap(),
    /** Offered while nobody else is on the board. */
    val inviteUrl: String? = null,
    val joining: Boolean = false,
    val joinError: AppError? = null,
) {
    val board: Leaderboard?
        get() = boards[selected]

    val boardError: AppError?
        get() = errors[selected]

    fun joined(board: Board): LeaderboardUiState =
        boards[board]?.let { copy(boards = boards + (board to it.copy(sharing = true))) } ?: this
}

sealed interface LeaderboardEvent {
    data class Pick(val board: Board) : LeaderboardEvent

    /** Shares what the board ranks, so friends see you on it. */
    data object Join : LeaderboardEvent

    data object Refresh : LeaderboardEvent

    data object Back : LeaderboardEvent
}
