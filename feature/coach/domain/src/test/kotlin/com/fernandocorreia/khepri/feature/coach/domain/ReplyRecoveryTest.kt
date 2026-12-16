package com.fernandocorreia.khepri.feature.coach.domain

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.feature.coach.domain.model.ApprovalCall
import com.fernandocorreia.khepri.feature.coach.domain.model.ChatMessage
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationDetail
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationKind
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationSummary
import com.fernandocorreia.khepri.feature.coach.domain.model.ReplyRecovery
import com.fernandocorreia.khepri.feature.coach.domain.model.Role
import com.fernandocorreia.khepri.feature.coach.domain.model.ToolApproval
import java.time.Instant
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ReplyRecoveryTest {
    private val now = Instant.parse("2026-12-13T10:00:00Z")

    @Test
    fun `a recent unanswered question means the reply is on its way`() {
        assertTrue(ReplyRecovery.replyInFlight(detail(Role.User to now.minusSeconds(30)), now))
    }

    @Test
    fun `an old unanswered question is not waited on`() {
        assertFalse(ReplyRecovery.replyInFlight(detail(Role.User to now.minusSeconds(10 * 60)), now))
        assertTrue(ReplyRecovery.replyInFlight(detail(Role.User to now.minusSeconds(10 * 60 - 1)), now))
    }

    @Test
    fun `an answered question or a question for the person is not a reply on its way`() {
        assertFalse(ReplyRecovery.replyInFlight(detail(Role.User to now, Role.Coach to now), now))
        assertFalse(ReplyRecovery.replyInFlight(detail(Role.User to now, approval = approval), now))
        assertFalse(ReplyRecovery.replyInFlight(detail(), now))
    }

    @Test
    fun `the coach's last word ends the wait, the person's keeps it`() {
        assertTrue(ReplyRecovery.stillOwed(detail(Role.User to now), waitingOnTools = false))
        assertFalse(ReplyRecovery.stillOwed(detail(Role.User to now, Role.Coach to now), waitingOnTools = false))
        assertFalse(ReplyRecovery.stillOwed(detail(), waitingOnTools = false))
    }

    @Test
    fun `a pending approval waits only on running tools`() {
        assertTrue(ReplyRecovery.stillOwed(detail(Role.User to now, approval = approval), waitingOnTools = true))
        assertFalse(ReplyRecovery.stillOwed(detail(Role.User to now, approval = approval), waitingOnTools = false))
    }

    @Test
    fun `a cut connection is an interruption unless the person stopped it`() {
        val cut = AppError.Network(interrupted = true)
        assertTrue(ReplyRecovery.isInterruption(cut, stoppedByPerson = false))
        assertFalse(ReplyRecovery.isInterruption(cut, stoppedByPerson = true))
        assertFalse(ReplyRecovery.isInterruption(AppError.Network(interrupted = false), stoppedByPerson = false))
        assertFalse(ReplyRecovery.isInterruption(AppError.Server(503, "busy", null), stoppedByPerson = false))
    }

    private val approval = ToolApproval("m9", listOf(ApprovalCall("log_water", "Log water")))

    private fun detail(vararg messages: Pair<Role, Instant>, approval: ToolApproval? = null) =
        ConversationDetail(
            conversation = ConversationSummary("c1", "Chat", ConversationKind.Chat, ended = false, updatedAt = now),
            messages =
                messages.mapIndexed { i, (role, at) ->
                    ChatMessage("m$i", role, "text", emptyList(), emptyList(), helpful = null, createdAt = at)
                },
            nextBefore = null,
            pendingApproval = approval,
            awaitingResume = false,
        )
}
