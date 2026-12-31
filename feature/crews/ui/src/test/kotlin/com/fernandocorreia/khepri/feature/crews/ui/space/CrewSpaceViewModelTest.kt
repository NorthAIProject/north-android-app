package com.fernandocorreia.khepri.feature.crews.ui.space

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

class CrewSpaceViewModelTest : CrewsModelTest() {
    private val route = Route.CrewSpace("c1", null, "o1", "Runners")
    private val gone = Outcome.Err(AppError.NotFound(null))
    private val model by lazy {
        CrewSpaceViewModel(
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

    private fun send(vararg events: CrewSpaceEvent) {
        events.forEach(model::onEvent)
        settle()
    }

    private fun pick(kind: ChallengeKind?) = CrewSpaceEvent.Challenge { it.copy(kind = kind) }

    private fun aim(target: Int) = CrewSpaceEvent.Challenge { it.copy(target = target) }

    @Test
    fun `it is called what the list called it until the board is here`() {
        assertEquals("Runners", CrewSpaceUiState(route.name).title)
        assertEquals("Morning runners", state.title)
    }

    @Test
    fun `the owner takes somebody out, once, without a question`() {
        model
        server.gate = CompletableDeferred()
        send(CrewSpaceEvent.Remove(previewLeo), CrewSpaceEvent.Remove(previewLeo))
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
        send(CrewSpaceEvent.Remove(previewLeo))
        assertEquals(mapOf("u2" to offline), state.refused)
        assertEquals(previewBoard, board)
        server.refusal = null
        send(CrewSpaceEvent.Remove(previewLeo))
        assertEquals(emptyMap<String, AppError>(), state.refused)
    }

    @Test
    fun `blocking asks first, and Friends hears of it`() {
        send(CrewSpaceEvent.AskToBlock(previewLeo))
        assertEquals(BoardQuestion.Block(previewLeo), state.question)
        send(CrewSpaceEvent.No)
        assertNull(state.question)
        assertEquals(emptyList<String>(), server.asked)
        send(CrewSpaceEvent.AskToBlock(previewLeo), CrewSpaceEvent.Yes)
        assertEquals(listOf("block u2"), server.asked)
        assertEquals(listOf(DataScope.Social), bus.emitted)
    }

    @Test
    fun `leaving asks first, closes the page and is no news to you`() {
        send(CrewSpaceEvent.AskToLeave)
        assertEquals(BoardQuestion.Leave, state.question)
        // The page hears its own write and finds no crew.
        server.board = gone
        send(CrewSpaceEvent.Yes)
        assertEquals(listOf("remove u1"), server.asked)
        assertEquals(setOf<Route>(route), navigator.closed.toSet())
        assertFalse(state.isGone)
    }

    @Test
    fun `leaving that fails says so and stays`() {
        model
        server.refusal = offline
        send(CrewSpaceEvent.AskToLeave, CrewSpaceEvent.Yes)
        assertEquals(offline, state.leaveError)
        assertFalse(state.leaving)
        assertEquals(emptyList<Route>(), navigator.closed)
    }

    @Test
    fun `taken out by somebody else, it says so once it is read, whatever was being asked`() {
        send(CrewSpaceEvent.AskToLeave)
        server.board = gone
        send(CrewSpaceEvent.Refresh)
        assertTrue(state.isGone)
        assertNull(state.question)
        send(CrewSpaceEvent.Back)
        assertEquals(listOf<Route>(route), navigator.closed)
    }

    @Test
    fun `a change refused because you are out says that you are`() {
        model
        server.refusal = AppError.NotFound(null)
        server.board = gone
        send(aim(4), CrewSpaceEvent.SetChallenge)
        assertTrue(state.isGone)
    }

    @Test
    fun `the challenge is edited from what it is, and set`() {
        model
        send(CrewSpaceEvent.SetChallenge)
        assertEquals(emptyList<String>(), server.asked)
        send(pick(ChallengeKind.Workouts), aim(4))
        assertEquals(ChallengeDraft(ChallengeKind.Workouts, 4), state.draft)
        val set = Challenge(ChallengeKind.Workouts, 4)
        server.board = Outcome.Ok(previewBoard.copy(challenge = set))
        send(CrewSpaceEvent.SetChallenge)
        assertEquals(listOf("challenge $set"), server.asked)
        assertEquals(set, board.challenge)
        assertNull(state.draft)
    }

    @Test
    fun `no challenge takes it away`() {
        send(pick(null))
        server.board = Outcome.Ok(previewBoard.copy(challenge = null))
        send(CrewSpaceEvent.SetChallenge)
        assertEquals(listOf("challenge null"), server.asked)
        assertNull(board.challenge)
    }

    @Test
    fun `a refused challenge keeps what was chosen`() {
        model
        server.refusal = offline
        send(aim(6), CrewSpaceEvent.SetChallenge)
        assertEquals(ChallengeDraft(ChallengeKind.CheckIns, 6), state.draft)
        assertEquals(offline, state.challengeError)
        assertEquals(previewBoard.challenge, board.challenge)
        send(aim(7))
        assertNull(state.challengeError)
    }

    @Test
    fun `a link for the crew already open reads it again`() {
        model
        send(CrewSpaceEvent.Reopened)
        assertEquals(2, server.reads)
    }
}
