package com.fernandocorreia.khepri.feature.coach.ui.thread

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.feature.coach.domain.model.ApprovalCall
import com.fernandocorreia.khepri.feature.coach.domain.model.CoachEvent
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationKind
import com.fernandocorreia.khepri.feature.coach.domain.model.MAX_ATTACHMENT_BYTES
import com.fernandocorreia.khepri.feature.coach.domain.model.Role
import com.fernandocorreia.khepri.feature.coach.domain.model.ToolApproval
import com.fernandocorreia.khepri.feature.coach.ui.FakeCoachRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.launch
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
    fun `a plate is corrected by typing past its card`() {
        coach.reply = listOf(CoachEvent.Approval(plateApproval), CoachEvent.Done(null))
        open()
        send("What is on this plate?")
        assertEquals(plateApproval, state.pendingApproval)
        assertTrue(state.canSend, "a correction can be typed")

        coach.reply = listOf(CoachEvent.Token("Noted."), CoachEvent.Done("stored-3"))
        send("The rice was 200 g")
        assertNull(state.pendingApproval, "the server withdrew the card")
        assertEquals(listOf("What is on this plate?", "The rice was 200 g"), coach.sent)
        model.onEvent(ThreadEvent.Decide(approve = true))
        settle()
        assertEquals(emptyList<Boolean>(), coach.decisions)
    }

    @Test
    fun `a photo from the camera is attached, and its file deleted`() {
        open()
        model.onEvent(ThreadEvent.TakePhoto)
        settle()
        assertEquals(ThreadEffect.OpenCamera("capture-1"), effects.last())
        assertEquals(setOf("capture-1"), captures.here)
        picked.files["capture-1"] = PickedFile("file:///1", "photo.jpg", "image/jpeg", size = 4)
        model.onEvent(ThreadEvent.CameraClosed(taken = true))
        settle()
        assertEquals(FakeCoachRepository.UPLOADED, state.attachment)
        assertEquals(emptySet<String>(), captures.here)
    }

    @Test
    fun `a camera closed without a photo leaves nothing, and a full phone says so`() {
        open()
        model.onEvent(ThreadEvent.TakePhoto)
        settle()
        model.onEvent(ThreadEvent.CameraClosed(taken = false))
        settle()
        assertEquals(emptySet<String>(), captures.here)
        assertNull(state.attachment)
        captures.isFull = true
        model.onEvent(ThreadEvent.TakePhoto)
        settle()
        assertEquals(AttachmentProblem.Unreadable, state.attachmentError)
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

        attach(pdf)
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
        attach(pdf)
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
        attach(pdf)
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
        attach(pdf.copy(name = "notes.xls"))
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
            attach(pdf)
            settle()
            assertNull(state.attachment)
            assertEquals(AttachmentProblem.Unavailable, state.attachmentError, "$error")
        }
    }

    @Test
    fun `a file over the limit is not uploaded`() {
        open()
        attach(pdf.copy(size = MAX_ATTACHMENT_BYTES + 1))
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

    // Task 3 groundwork

    @Test
    fun `only a reply that finishes by itself earns done`() {
        coach.reply = listOf(CoachEvent.Token("Hi."), CoachEvent.Done("r1"))
        open()
        send("Hello")
        assertEquals(listOf<ThreadEffect>(ThreadEffect.ReplyDone), effects)
        assertEquals(1, reviewed.stored.value.successCount, "and counts towards the rating prompt")

        coach.reply = listOf(CoachEvent.Approval(planApproval), CoachEvent.Done(null))
        send("Make me a plan")
        assertEquals(1, effects.size, "a turn that stops to ask is not done")
    }

    @Test
    fun `a reply that ends in an error earns no done`() {
        coach.reply = listOf(CoachEvent.Failed("The coach is busy right now."), CoachEvent.Done(null))
        open()
        send("Hello")
        assertTrue(effects.isEmpty())
    }

    @Test
    fun `a reply that ends off screen earns no done`() {
        val events = Channel<CoachEvent>(Channel.UNLIMITED)
        coach.replyEvents = events.consumeAsFlow()
        open()
        events.trySend(CoachEvent.Token("Hi."))
        send("Hello")
        model.onEvent(ThreadEvent.Background)
        events.trySend(CoachEvent.Done("r1"))
        events.close()
        settle()
        assertEquals(ThreadPhase.Ready, state.phase)
        assertTrue(effects.isEmpty(), "a flash buffered now would show on return")
        assertEquals(0, reviewed.stored.value.successCount)
    }

    @Test
    fun `a stopped reply earns no done`() {
        coach.reply = listOf(CoachEvent.Token("Hands "))
        coach.replyHangs = true
        open()
        send("How do I do a push-up?")
        model.onEvent(ThreadEvent.Stop)
        settle()
        assertTrue(effects.isEmpty())
        assertEquals(0, reviewed.stored.value.successCount)
    }

    @Test
    fun `each exercise in a reply is looked up once`() {
        coach.reply = listOf(CoachEvent.Exercises(listOf("push-up")), CoachEvent.Done("r1"))
        open()
        send("How do I do a push-up?")
        send("And again?")
        assertEquals(listOf("push-up"), catalog.lookups)
        assertEquals("Push-Up", (state.exercises["push-up"] as ExerciseCard.Found).exercise.name)
    }

    @Test
    fun `a file the picker hands over that cannot be read says so`() {
        open()
        model.onEvent(ThreadEvent.Attach("content://picked/gone", photo = true))
        settle()
        assertEquals(AttachmentProblem.Unreadable, state.attachmentError)
        assertTrue(coach.uploads.isEmpty())
    }

    @Test
    fun `a failed send stays when the screen comes back`() {
        coach.replyFailure = AppError.Server(503, "The coach is busy right now.", null)
        open()
        send("Hello")
        collector?.cancel()
        main.dispatcher.scheduler.advanceTimeBy(6_000)
        settle()
        collector = watching.launch(main.dispatcher) { model.state.collect {} }
        settle()
        assertEquals(listOf("Hello"), state.messages.map { it.text }, "the unsent question is still there")
        assertEquals(1, coach.fetches, "coming back does not refetch")
    }

    @Test
    fun `nothing sends while a photo is being prepared, and it is deleted once it has gone up`() {
        open()
        model.onEvent(ThreadEvent.ComposerChanged("What do you see?"))
        picked.gate = CompletableDeferred()
        attach(pdf)
        settle()
        assertTrue(state.uploading)
        assertFalse(state.canSendMessage, "the message would go without the photo")
        picked.gate?.complete(Unit)
        settle()
        assertEquals(pdf.name, state.attachment?.name)
        assertEquals(listOf(pdf), picked.released)
    }

    @Test
    fun `a photo removed while it is prepared is deleted, never uploaded`() {
        open()
        picked.gate = CompletableDeferred()
        attach(pdf)
        settle()
        model.onEvent(ThreadEvent.RemoveAttachment)
        picked.gate?.complete(Unit)
        settle()
        assertNull(state.attachment)
        assertFalse(state.uploading)
        assertEquals(listOf(pdf), picked.released)
    }

    @Test
    fun `New chat starts one conversation however often it is tapped, and opens it`() {
        open()
        coach.startGate = CompletableDeferred()
        model.onEvent(ThreadEvent.New(reflection = true))
        model.onEvent(ThreadEvent.New(reflection = false))
        settle()
        assertEquals(true, state.startingChat)
        coach.startGate?.complete(Unit)
        settle()
        assertEquals(false, state.startingChat)
        assertEquals(listOf(ConversationKind.Reflection), coach.starts)
        assertEquals(listOf<ThreadEffect>(ThreadEffect.Open("new1")), effects)
    }

    @Test
    fun `a New chat that does not start says why and keeps the thread`() {
        answers(ok(question))
        open()
        coach.startFailure = AppError.Network(interrupted = false)
        model.onEvent(ThreadEvent.New(reflection = false))
        settle()
        assertEquals(AppError.Network(interrupted = false), state.newChatError)
        assertEquals(1, state.messages.size)
        assertEquals(emptyList<ThreadEffect>(), effects)
        model.onEvent(ThreadEvent.DismissNewChatError)
        assertEquals(null, state.newChatError)
    }
}
