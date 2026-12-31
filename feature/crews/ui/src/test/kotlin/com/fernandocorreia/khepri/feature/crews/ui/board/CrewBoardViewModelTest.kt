package com.fernandocorreia.khepri.feature.crews.ui.board

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.crews.domain.model.Challenge
import com.fernandocorreia.khepri.feature.crews.domain.model.ChallengeKind
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewBoard
import com.fernandocorreia.khepri.feature.crews.domain.usecase.BlockMember
import com.fernandocorreia.khepri.feature.crews.domain.usecase.LoadCrewBoard
import com.fernandocorreia.khepri.feature.crews.domain.usecase.RemoveMember
import com.fernandocorreia.khepri.feature.crews.domain.usecase.SetChallenge
import com.fernandocorreia.khepri.feature.crews.ui.CrewsModelTest
import com.fernandocorreia.khepri.feature.crews.ui.components.previewAna
import com.fernandocorreia.khepri.feature.crews.ui.components.previewBoard
import com.fernandocorreia.khepri.feature.crews.ui.components.previewLeo
import com.fernandocorreia.khepri.feature.crews.ui.components.previewMe
import kotlinx.coroutines.CompletableDeferred
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CrewBoardViewModelTest : CrewsModelTest() {
    private val route = Route.CrewSpace("c1", null, "o1", "Runners")
    private val gone = Outcome.Err(AppError.NotFound(null))
    private val model by lazy {
        CrewBoardViewModel(
                route,
                LoadCrewBoard(server),
                BoardWrites(
                    RemoveMember(server, writes),
                    BlockMember(server, writes),
                    SetChallenge(server, writes),
                ),
                navigator,
                clock,
                bus,
            )
            .also { watch(it.state) }
    }
    private val state
        get() = model.state.value

    private val board: CrewBoard
        get() = (state.page.content as Loadable.Content).value

    private fun send(vararg events: CrewBoardEvent) {
        events.forEach(model::onEvent)
        settle()
    }

    private fun pick(kind: ChallengeKind?) = CrewBoardEvent.Challenge { it.copy(kind = kind) }

    private fun aim(target: Int) = CrewBoardEvent.Challenge { it.copy(target = target) }

    @Test
    fun `the owner takes somebody out, once, without a question`() {
        model
        server.gate = CompletableDeferred()
        send(CrewBoardEvent.Remove(previewLeo), CrewBoardEvent.Remove(previewLeo))
        assertEquals(setOf("u2"), state.changing)
        server.board = Outcome.Ok(previewBoard.copy(members = listOf(previewMe, previewAna)))
        server.gate?.complete(Unit)
        settle()
        assertEquals(listOf("remove u2"), server.asked)
        assertEquals(listOf(previewMe, previewAna), board.members)
        assertEquals(emptySet<String>(), state.changing)
    }

    @Test
    fun `a refusal stays with its member until it is tried again`() {
        model
        server.refusal = offline
        send(CrewBoardEvent.Remove(previewLeo))
        assertEquals(mapOf("u2" to offline), state.refused)
        assertEquals(previewBoard, board)
        server.refusal = null
        send(CrewBoardEvent.Remove(previewLeo))
        assertEquals(emptyMap<String, AppError>(), state.refused)
    }

    @Test
    fun `blocking asks first, and Friends hears of it`() {
        send(CrewBoardEvent.AskToBlock(previewLeo))
        assertEquals(BoardQuestion.Block(previewLeo), state.question)
        send(CrewBoardEvent.No)
        assertNull(state.question)
        assertEquals(emptyList<String>(), server.asked)
        send(CrewBoardEvent.AskToBlock(previewLeo), CrewBoardEvent.Yes)
        assertEquals(listOf("block u2"), server.asked)
        assertEquals(listOf(DataScope.Social), bus.emitted)
    }

    @Test
    fun `leaving asks first, closes the page and is no news to you`() {
        send(CrewBoardEvent.AskToLeave)
        assertEquals(BoardQuestion.Leave, state.question)
        // The page hears its own write and finds no crew.
        server.board = gone
        send(CrewBoardEvent.Yes)
        assertEquals(listOf("remove u1"), server.asked)
        assertEquals(setOf<Route>(route), navigator.closed.toSet())
        assertFalse(state.isGone)
        // The page then says nothing of being taken out either.
        assertTrue(model.leaving.value)
    }

    @Test
    fun `leaving that fails says so and stays`() {
        model
        server.refusal = offline
        send(CrewBoardEvent.AskToLeave, CrewBoardEvent.Yes)
        assertEquals(offline, state.leaveError)
        assertFalse(model.leaving.value)
        assertEquals(emptyList<Route>(), navigator.closed)
    }

    @Test
    fun `taken out by somebody else, it says so once it is read, whatever was being asked`() {
        send(CrewBoardEvent.AskToLeave)
        server.board = gone
        send(CrewBoardEvent.Refresh)
        assertTrue(state.isGone)
        assertNull(state.question)
    }

    @Test
    fun `a change refused because you are out says that you are`() {
        model
        server.refusal = AppError.NotFound(null)
        server.board = gone
        send(aim(4), CrewBoardEvent.SetChallenge)
        assertTrue(state.isGone)
    }

    @Test
    fun `the challenge is edited from what it is, and set`() {
        model
        send(CrewBoardEvent.SetChallenge)
        assertEquals(emptyList<String>(), server.asked)
        send(pick(ChallengeKind.Workouts), aim(4))
        assertEquals(ChallengeDraft(ChallengeKind.Workouts, 4), state.draft)
        val set = Challenge(ChallengeKind.Workouts, 4)
        server.board = Outcome.Ok(previewBoard.copy(challenge = set))
        send(CrewBoardEvent.SetChallenge)
        assertEquals(listOf("challenge $set"), server.asked)
        assertEquals(set, board.challenge)
        assertNull(state.draft)
    }

    @Test
    fun `no challenge takes it away`() {
        send(pick(null))
        server.board = Outcome.Ok(previewBoard.copy(challenge = null))
        send(CrewBoardEvent.SetChallenge)
        assertEquals(listOf("challenge null"), server.asked)
        assertNull(board.challenge)
    }

    @Test
    fun `a refused challenge keeps what was chosen`() {
        model
        server.refusal = offline
        send(aim(6), CrewBoardEvent.SetChallenge)
        assertEquals(ChallengeDraft(ChallengeKind.CheckIns, 6), state.draft)
        assertEquals(offline, state.challengeError)
        assertEquals(previewBoard.challenge, board.challenge)
        send(aim(7))
        assertNull(state.challengeError)
    }
}
