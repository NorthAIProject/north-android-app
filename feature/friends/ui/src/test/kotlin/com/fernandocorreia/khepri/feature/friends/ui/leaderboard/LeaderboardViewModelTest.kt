package com.fernandocorreia.khepri.feature.friends.ui.leaderboard

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.friends.domain.model.Board
import com.fernandocorreia.khepri.feature.friends.domain.model.Leaderboard
import com.fernandocorreia.khepri.feature.friends.domain.model.XpSummary
import com.fernandocorreia.khepri.feature.friends.domain.repository.LeaderboardRepository
import com.fernandocorreia.khepri.feature.friends.domain.usecase.JoinBoard
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadBoard
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadOverview
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadXp
import com.fernandocorreia.khepri.feature.friends.ui.FakeSocial
import com.fernandocorreia.khepri.feature.friends.ui.FriendsModelTest
import com.fernandocorreia.khepri.feature.friends.ui.friends.previewSharing
import kotlinx.coroutines.CompletableDeferred
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private class FakeBoards : LeaderboardRepository {
    val asked = mutableListOf<Board>()
    var xp: Outcome<XpSummary> = Outcome.Ok(previewXp)
    val answers = Board.entries.associateWith<Board, Outcome<Leaderboard>> { Outcome.Ok(previewBoard) }.toMutableMap()
    val gates = mutableMapOf<Board, CompletableDeferred<Unit>>()

    override suspend fun summary() = xp

    override suspend fun board(board: Board): Outcome<Leaderboard> {
        asked += board
        val answer = answers.getValue(board)
        gates[board]?.await()
        return answer
    }
}

class LeaderboardViewModelTest : FriendsModelTest() {
    private val boards = FakeBoards()
    private val server = FakeSocial()
    private val saved = SavedStateHandle()
    private val alone = previewBoard.copy(entries = previewBoard.entries.take(1), sharing = false)

    private fun open() =
        LeaderboardViewModel(
                LeaderboardReads(LoadXp(boards), LoadBoard(boards), LoadOverview(server)),
                JoinBoard(server, social),
                navigator,
                clock,
                bus,
                saved,
            )
            .also { watch(it.state) }

    private val model by lazy(::open)
    private val state
        get() = model.state.value

    private fun send(event: LeaderboardEvent) {
        model.onEvent(event)
        settle()
    }

    @Test
    fun `it opens on this week's XP, and a pick reads only that board`() {
        model
        assertEquals(Loadable.Content(previewXp), state.page.content)
        assertEquals(previewBoard, state.board)
        send(LeaderboardEvent.Pick(Board.Streak))
        assertEquals(listOf(Board.XpWeek, Board.Streak), boards.asked)
        assertEquals(Board.Streak, open().state.value.selected)
    }

    @Test
    fun `a slow answer never shows as another board`() {
        model
        boards.gates[Board.Streak] = CompletableDeferred()
        boards.answers[Board.Streak] = Outcome.Ok(alone)
        send(LeaderboardEvent.Pick(Board.Streak))
        assertNull(state.board)
        send(LeaderboardEvent.Pick(Board.Workouts))
        boards.gates.getValue(Board.Streak).complete(Unit)
        settle()
        assertEquals(previewBoard, state.board)
    }

    @Test
    fun `an older read of the same board does not replace a newer one`() {
        val gate = CompletableDeferred<Unit>()
        boards.gates[Board.XpWeek] = gate
        boards.answers[Board.XpWeek] = Outcome.Ok(alone)
        model
        boards.gates.clear()
        boards.answers[Board.XpWeek] = Outcome.Ok(previewBoard)
        send(LeaderboardEvent.Pick(Board.XpWeek))
        gate.complete(Unit)
        settle()
        assertEquals(previewBoard, state.board)
    }

    @Test
    fun `a board that fails says so under its own name`() {
        model
        boards.answers[Board.Streak] = Outcome.Err(offline)
        send(LeaderboardEvent.Pick(Board.Streak))
        assertEquals(offline, state.boardError)
        send(LeaderboardEvent.Pick(Board.XpWeek))
        assertNull(state.boardError)
        boards.answers[Board.Streak] = Outcome.Ok(previewBoard)
        send(LeaderboardEvent.Pick(Board.Streak))
        assertNull(state.boardError)
    }

    @Test
    fun `without the XP it did not load`() {
        boards.xp = Outcome.Err(offline)
        model
        assertEquals(Loadable.Failed(offline), state.page.content)
    }

    @Test
    fun `alone on a board, your invite link is offered`() {
        model
        assertFalse("overview" in server.asked)
        boards.answers[Board.Streak] = Outcome.Ok(alone)
        send(LeaderboardEvent.Pick(Board.Streak))
        assertEquals("https://kheprios.com/i/k7m2p9qx4r", state.inviteUrl)
        send(LeaderboardEvent.Pick(Board.Streak))
        assertEquals(1, server.asked.count { it == "overview" })
    }

    @Test
    fun `sharing from a board turns on only its switch and shows at once`() {
        boards.answers[Board.Streak] = Outcome.Ok(alone)
        model
        send(LeaderboardEvent.Pick(Board.Streak))
        assertEquals(false, state.board?.sharing)
        boards.gates[Board.Streak] = CompletableDeferred()
        send(LeaderboardEvent.Join)
        assertEquals(Outcome.Ok(previewSharing.copy(streaks = true)), server.shared)
        assertEquals(true, state.board?.sharing)
        assertFalse(state.joining)
    }

    @Test
    fun `sharing XP puts you on both XP boards`() {
        boards.answers[Board.XpWeek] = Outcome.Ok(alone)
        boards.answers[Board.XpAll] = Outcome.Ok(alone)
        model
        send(LeaderboardEvent.Pick(Board.XpAll))
        Board.entries.forEach { boards.gates[it] = CompletableDeferred() }
        send(LeaderboardEvent.Join)
        send(LeaderboardEvent.Pick(Board.XpWeek))
        assertEquals(true, state.board?.sharing)
    }

    @Test
    fun `a refusal does not show under another board`() {
        model
        server.refusal = offline
        server.gate = CompletableDeferred()
        send(LeaderboardEvent.Join)
        send(LeaderboardEvent.Pick(Board.Streak))
        server.gate?.complete(Unit)
        settle()
        assertNull(state.joinError)
        assertFalse(state.joining)
    }

    @Test
    fun `sharing that fails says why, and goes once`() {
        boards.answers[Board.XpWeek] = Outcome.Ok(alone)
        model
        server.refusal = AppError.Server(500, null, null)
        server.gate = CompletableDeferred()
        send(LeaderboardEvent.Join)
        send(LeaderboardEvent.Join)
        assertTrue(state.joining)
        server.gate?.complete(Unit)
        settle()
        assertEquals(server.refusal, state.joinError)
        assertEquals(1, server.asked.count { it == "share" })
        send(LeaderboardEvent.Pick(Board.Streak))
        assertNull(state.joinError)
    }
}
