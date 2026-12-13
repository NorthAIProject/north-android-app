package com.fernandocorreia.khepri.feature.coach.ui.thread

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.coach.domain.model.ApprovalCall
import com.fernandocorreia.khepri.feature.coach.domain.model.CoachEvent
import com.fernandocorreia.khepri.feature.coach.domain.model.MAX_ATTACHMENT_BYTES
import com.fernandocorreia.khepri.feature.coach.domain.model.Role
import com.fernandocorreia.khepri.feature.coach.domain.model.ToolApproval
import com.fernandocorreia.khepri.feature.coach.ui.FakeCoachRepository
import kotlinx.coroutines.CompletableDeferred
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Ported by name from iOS `ConversationStoreTests`, as plain tests on a hand-advanced Main. */
internal class ThreadViewModelTest : ThreadViewModelHarness() {
    // ConversationStoreTests

    @Test
    fun `a reply streams into one message that becomes the stored one`() {
        coach.reply =
            listOf(
                CoachEvent.Token("Hands under "),
                CoachEvent.Token("shoulders."),
                CoachEvent.Exercises(listOf("push-up")),
                CoachEvent.Done("stored-1"),
            )
        open()
        send("How do I do a push-up?")

        assertEquals(listOf(Role.User, Role.Coach), state.messages.map { it.role })
        val reply = state.messages.last()
        assertEquals("Hands under shoulders.", reply.text)
        assertEquals(listOf("push-up"), reply.exercises)
        assertEquals("stored-1", reply.id)
        assertTrue(reply.stored && !reply.streaming)
        assertEquals(listOf("How do I do a push-up?"), coach.sent)
        assertEquals(emptyList<DataScope>(), bus.emitted, "a plain reply changes nothing else")
        assertEquals("", state.composer)
    }

    @Test
    fun `a turn that stops to ask leaves no empty bubble`() {
        val approval =
            ToolApproval("m9", listOf(ApprovalCall("log_check_in", "Log today's check-in: mood 4, energy 3")))
        coach.reply = listOf(CoachEvent.Approval(approval), CoachEvent.Done(null))
        coach.resume = listOf(CoachEvent.Token("Logged."), CoachEvent.Done("stored-2"))
        open()
        send("Log my check-in")
        assertEquals(listOf(Role.User), state.messages.map { it.role })
        assertEquals(approval, state.pendingApproval)
        assertFalse(state.canSend, "the coach is waiting on an answer")

        model.onEvent(ThreadEvent.Decide(approve = true))
        settle()
        assertEquals(listOf(true), coach.decisions)
        assertNull(state.pendingApproval)
        assertEquals("Logged.", state.messages.last().text)
        assertEquals(DataScope.entries + DataScope.entries, bus.emitted, "on approval, and once the tools' reply ends")
    }

    @Test
    fun `a second tap while allowing sends nothing`() {
        coach.reply = listOf(CoachEvent.Approval(planApproval), CoachEvent.Done(null))
        coach.resume = listOf(CoachEvent.Token("Done."), CoachEvent.Done("stored-2"))
        val gate = CompletableDeferred<Unit>()
        coach.decisionGate = gate
        open()
        send("Make me a plan")

        model.onEvent(ThreadEvent.Decide(approve = true))
        settle()
        assertTrue(state.deciding)
        model.onEvent(ThreadEvent.Decide(approve = true))
        gate.complete(Unit)
        settle()
        assertEquals(listOf(true), coach.decisions, "the second tap must not reach the server")
        assertFalse(state.deciding)
    }

    @Test
    fun `a failed allow keeps the question to try again`() {
        coach.reply = listOf(CoachEvent.Approval(planApproval), CoachEvent.Done(null))
        coach.decision = Outcome.Err(AppError.Server(503, "The coach is busy right now.", null))
        open()
        send("Make me a plan")

        model.onEvent(ThreadEvent.Decide(approve = true))
        settle()
        assertEquals(planApproval, state.pendingApproval)
        assertEquals(ReplyProblem.Failed(AppError.Server(503, "The coach is busy right now.", null)), state.replyError)
        assertFalse(state.deciding, "the buttons come back so the person can try again")
    }

    @Test
    fun `a failed reply shows its reason and keeps the question`() {
        coach.reply = listOf(CoachEvent.Failed("The coach is busy right now."), CoachEvent.Done(null))
        open()
        send("Hello")
        assertEquals(listOf("Hello"), state.messages.map { it.text })
        assertEquals(ReplyProblem.Said("The coach is busy right now."), state.replyError)
    }

    @Test
    fun `a reply refused before the stream says why`() {
        coach.replyFailure = AppError.Server(503, "The coach is busy right now.", null)
        open()
        send("Hello")
        assertEquals(listOf("Hello"), state.messages.map { it.text })
        assertEquals(ReplyProblem.Failed(AppError.Server(503, "The coach is busy right now.", null)), state.replyError)
        assertFalse(state.awaitingReply)
        assertTrue(state.canSend)
    }

    @Test
    fun `rating the same way twice clears it`() {
        answers(ok(coach.message("r1", Role.Coach, "Try this.")))
        open()
        model.onEvent(ThreadEvent.Rate("r1", helpful = true))
        settle()
        assertEquals(true, state.messages.first().helpful)
        model.onEvent(ThreadEvent.Rate("r1", helpful = true))
        settle()
        assertNull(state.messages.first().helpful)
        assertEquals(listOf(true, null), coach.ratings)
    }

    @Test
    fun `a failed rating puts the old one back`() {
        answers(ok(coach.message("r1", Role.Coach, "Try this.")))
        coach.rating = Outcome.Err(AppError.Network(interrupted = false))
        open()
        model.onEvent(ThreadEvent.Rate("r1", helpful = false))
        settle()
        assertNull(state.messages.first().helpful)
    }

    @Test
    fun `a message carries the attachment then lets it go`() {
        coach.reply = listOf(CoachEvent.Token("Got it."), CoachEvent.Done("stored-1"))
        val gate = CompletableDeferred<Unit>()
        coach.uploadGate = gate
        open()

        model.onEvent(ThreadEvent.Attach(pdf))
        settle()
        assertTrue(state.uploading)
        model.onEvent(ThreadEvent.ComposerChanged("hello"))
        assertFalse(state.canSendMessage, "nothing goes while the file is on its way")
        model.onEvent(ThreadEvent.Send)
        settle()
        assertTrue(coach.sent.isEmpty() && state.messages.isEmpty(), "sending during the upload sends nothing")
        gate.complete(Unit)
        settle()
        assertEquals(FakeCoachRepository.UPLOADED, state.attachment)
        model.onEvent(ThreadEvent.ComposerChanged(""))
        assertTrue(state.canSendMessage, "a file alone is a message")

        model.onEvent(ThreadEvent.Send)
        settle()
        assertEquals(listOf<String?>(FakeCoachRepository.UPLOADED.mediaId), coach.sentMedia)
        assertEquals(listOf(""), coach.sent)
        assertNull(state.attachment, "the next message starts without it")
        assertEquals(listOf(FakeCoachRepository.UPLOADED), state.messages.first().attachments)

        send("And one more thing")
        assertEquals(listOf(FakeCoachRepository.UPLOADED.mediaId, null), coach.sentMedia)
    }

    @Test
    fun `a removed attachment is not sent`() {
        coach.reply = listOf(CoachEvent.Token("Hi."), CoachEvent.Done("stored-1"))
        open()
        model.onEvent(ThreadEvent.Attach(pdf))
        settle()
        model.onEvent(ThreadEvent.RemoveAttachment)
        assertFalse(state.canSendMessage)
        send("Hello")
        assertEquals(listOf<String?>(null), coach.sentMedia)
    }

    @Test
    fun `removing a file still uploading drops it`() {
        val gate = CompletableDeferred<Unit>()
        coach.uploadGate = gate
        open()
        model.onEvent(ThreadEvent.Attach(pdf))
        settle()
        model.onEvent(ThreadEvent.RemoveAttachment)
        assertFalse(state.uploading)
        gate.complete(Unit)
        settle()
        assertNull(state.attachment)
        assertNull(state.attachmentError)
    }

    @Test
    fun `a refused file says why and sends nothing`() {
        val refusal =
            "I can read PDF, Word (.docx), Excel (.xlsx), CSV, TSV, text, Markdown and JSON files, or a photo."
        coach.upload = Outcome.Err(AppError.FieldValidation(refusal, mapOf("attachment" to refusal)))
        open()
        model.onEvent(ThreadEvent.Attach(pdf.copy(name = "notes.xls")))
        settle()
        assertNull(state.attachment)
        assertEquals(AttachmentProblem.Refused(refusal), state.attachmentError)
        assertFalse(state.canSendMessage)
    }

    @Test
    fun `an old server without uploads says so instead of not found`() {
        for (error in listOf(AppError.NotFound("That could not be found."), AppError.Server(405, null, null))) {
            coach.upload = Outcome.Err(error)
            open()
            model.onEvent(ThreadEvent.Attach(pdf))
            settle()
            assertNull(state.attachment)
            assertEquals(AttachmentProblem.Unavailable, state.attachmentError, "$error")
        }
    }

    @Test
    fun `a file over the limit is not uploaded`() {
        open()
        model.onEvent(ThreadEvent.Attach(pdf.copy(size = MAX_ATTACHMENT_BYTES + 1)))
        settle()
        assertTrue(coach.uploads.isEmpty())
        assertEquals(AttachmentProblem.TooLarge, state.attachmentError)
    }

    @Test
    fun `a file the picker could not read says so where an upload would`() {
        open()
        model.onEvent(ThreadEvent.AttachFailed)
        assertEquals(AttachmentProblem.Unreadable, state.attachmentError)
    }
}
