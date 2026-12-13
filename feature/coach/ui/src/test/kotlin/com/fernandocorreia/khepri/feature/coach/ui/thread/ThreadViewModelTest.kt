package com.fernandocorreia.khepri.feature.coach.ui.thread

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.coach.domain.model.ApprovalCall
import com.fernandocorreia.khepri.feature.coach.domain.model.CoachEvent
import com.fernandocorreia.khepri.feature.coach.domain.model.CoachStreamException
import com.fernandocorreia.khepri.feature.coach.domain.model.MAX_ATTACHMENT_BYTES
import com.fernandocorreia.khepri.feature.coach.domain.model.PickedFile
import com.fernandocorreia.khepri.feature.coach.domain.model.ReplyRecovery
import com.fernandocorreia.khepri.feature.coach.domain.model.Role
import com.fernandocorreia.khepri.feature.coach.domain.model.ToolApproval
import com.fernandocorreia.khepri.feature.coach.domain.repository.CoachRepository
import com.fernandocorreia.khepri.feature.coach.domain.usecase.DecideApproval
import com.fernandocorreia.khepri.feature.coach.domain.usecase.LoadConversation
import com.fernandocorreia.khepri.feature.coach.domain.usecase.ObserveThread
import com.fernandocorreia.khepri.feature.coach.domain.usecase.RateMessage
import com.fernandocorreia.khepri.feature.coach.domain.usecase.ReplyToCoach
import com.fernandocorreia.khepri.feature.coach.domain.usecase.ResumeReply
import com.fernandocorreia.khepri.feature.coach.domain.usecase.UploadAttachment
import com.fernandocorreia.khepri.feature.coach.ui.FakeCoachRepository
import com.fernandocorreia.khepri.feature.coach.ui.MovableClock
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

/**
 * Plain tests on a hand-advanced Main, ported by name from iOS `ConversationStoreTests` and
 * `ConversationRecoveryTests`.
 */
class ThreadViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val clock = MovableClock(Instant.parse("2026-12-13T10:00:00Z"))
    private val coach = FakeCoachRepository(clock)
    private val bus = FakeDataChangeBus()
    private val saved = SavedStateHandle()
    private lateinit var model: ThreadViewModel

    /** What the screen shows once queued work has run (time does not move). */
    private val state
        get() = main.dispatcher.scheduler.runCurrent().let { model.state.value }

    private val watching = CoroutineScope(SupervisorJob())

    @AfterEach fun stopWatching() = watching.cancel()

    /** Opens the thread as the screen does: by collecting its state. */
    private fun open(repository: CoachRepository = coach, handle: SavedStateHandle = saved): ThreadViewModel {
        val writes = immediateAccountWrites()
        model =
            ThreadViewModel(
                "c1",
                ObserveThread(repository),
                LoadConversation(repository),
                ReplyToCoach(repository),
                ResumeReply(repository, bus),
                DecideApproval(repository, bus, writes),
                RateMessage(repository, writes),
                UploadAttachment(repository, writes),
                clock,
                handle,
            )
        watching.launch(main.dispatcher) { model.state.collect {} }
        settle()
        return model
    }

    /** A coach whose thread fetches wait for [gate]. */
    private fun slowCoach(gate: CompletableDeferred<Unit>) =
        object : CoachRepository by coach {
            override suspend fun conversation(id: String, before: String?) =
                gate.await().let { coach.conversation(id, before) }
        }

    private fun settle() = main.dispatcher.scheduler.advanceUntilIdle()

    private fun send(text: String) {
        model.onEvent(ThreadEvent.ComposerChanged(text))
        model.onEvent(ThreadEvent.Send)
        settle()
    }

    private fun answers(
        vararg details: Outcome<com.fernandocorreia.khepri.feature.coach.domain.model.ConversationDetail>
    ) = coach.details.addAll(details)

    private fun ok(vararg messages: com.fernandocorreia.khepri.feature.coach.domain.model.ChatMessage) =
        Outcome.Ok(coach.detail(*messages))

    private val question = coach.message("u1", Role.User, "How do I do a push-up?")
    private val cut = AppError.Network(interrupted = true)
    private val planApproval = ToolApproval("m9", listOf(ApprovalCall("create_workout_plan", "Create a 4-day plan")))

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

    // ConversationRecoveryTests

    @Test
    fun `an interrupted reply is collected from the server`() {
        coach.reply = listOf(CoachEvent.Token("Hands "))
        coach.replyFailure = cut
        answers(ok(), ok(question), ok(question, coach.message("r1", Role.Coach, "Hands under shoulders.")))
        open()
        send("How do I do a push-up?")

        assertNull(state.replyError, "a cut connection is not the coach failing")
        assertEquals(listOf("How do I do a push-up?", "Hands under shoulders."), state.messages.map { it.text })
        assertTrue(state.messages.last().id == "r1" && state.messages.last().stored)
        assertFalse(state.awaitingReply)
        assertTrue(state.canSend)
    }

    @Test
    fun `a reply cut in the background is collected on return`() {
        coach.replyFailure = cut
        answers(ok(), ok(question, coach.message("r1", Role.Coach, "Here it is.")))
        open()
        model.onEvent(ThreadEvent.Background)
        send("Plan my week")
        assertTrue(state.awaitingReply)
        assertNull(state.replyError)
        assertFalse(state.canSend, "the reply is still owed")
        assertEquals(1, coach.fetches)

        model.onEvent(ThreadEvent.Foreground)
        settle()
        assertFalse(state.awaitingReply)
        assertEquals("Here it is.", state.messages.last().text)
    }

    @Test
    fun `a system-cancelled reply is collected`() {
        // The system closing the connection before a word arrived (iOS URLError.cancelled) is not the person's Stop.
        // OkHttp reports it as IOException("Canceled"), mapped to an interruption (core ApiCallTest pins that).
        coach.replyFailure = cut
        answers(ok(), ok(coach.message("u1", Role.User, "Hi"), coach.message("r1", Role.Coach, "Hello.")))
        open()
        send("Hi")
        assertEquals("Hello.", state.messages.last().text)
        assertNull(state.replyError)
    }

    @Test
    fun `a reply still not there after a while says so gently`() {
        coach.replyFailure = cut
        answers(ok(), ok(question))
        open()
        send("Hi")
        assertTrue(state.replyNote)
        assertNull(state.replyError)
        assertFalse(state.awaitingReply)
        assertTrue(state.canSend)
        assertEquals(1 + ReplyRecovery.ATTEMPTS, coach.fetches)
    }

    @Test
    fun `pulling to refresh after giving up shows the reply`() {
        coach.replyFailure = cut
        val unanswered = ok(question)
        answers(
            ok(),
            *Array(ReplyRecovery.ATTEMPTS) { unanswered },
            ok(question, coach.message("r1", Role.Coach, "Hello.")),
        )
        open()
        send("Hi")
        assertTrue(state.replyNote)

        model.onEvent(ThreadEvent.Refresh)
        settle()
        assertFalse(state.replyNote)
        assertEquals("Hello.", state.messages.last().text)
    }

    @Test
    fun `an interrupted reply that awaits resume is resumed`() {
        coach.replyFailure = cut
        coach.resume = listOf(CoachEvent.Token("Logged."), CoachEvent.Done("r2"))
        answers(ok(), Outcome.Ok(coach.detail(question, awaitingResume = true)))
        open()
        send("Log my check-in")
        assertEquals("r2", state.messages.last().id)
        assertEquals("Logged.", state.messages.last().text)
        assertEquals(1, coach.resumes)
        assertEquals(ThreadPhase.Ready, state.phase)
    }

    @Test
    fun `an interrupted allow waits for the tools then resumes`() {
        coach.reply = listOf(CoachEvent.Approval(planApproval), CoachEvent.Done(null))
        coach.resume = listOf(CoachEvent.Token("Your plan is ready."), CoachEvent.Done("r2"))
        coach.decision = Outcome.Err(cut)
        answers(
            ok(),
            Outcome.Ok(coach.detail(question, approval = planApproval)),
            Outcome.Ok(coach.detail(question, awaitingResume = true)),
        )
        open()
        send("Make me a plan")

        model.onEvent(ThreadEvent.Decide(approve = true))
        settle()
        assertEquals(listOf(true), coach.decisions, "never sent twice")
        assertNull(state.replyError)
        assertNull(state.pendingApproval)
        assertEquals("Your plan is ready.", state.messages.last().text)
        assertEquals("r2", state.messages.last().id)
        assertFalse(state.deciding)
    }

    @Test
    fun `allowing while the tools run is not an error`() {
        coach.reply = listOf(CoachEvent.Approval(planApproval), CoachEvent.Done(null))
        coach.resume = listOf(CoachEvent.Token("Done."), CoachEvent.Done("r2"))
        coach.decision = Outcome.Err(AppError.Conflict("this approval is already being resolved", null))
        answers(ok(), Outcome.Ok(coach.detail(question, awaitingResume = true)))
        open()
        send("Make me a plan")

        model.onEvent(ThreadEvent.Decide(approve = true))
        settle()
        assertNull(state.replyError)
        assertEquals("Done.", state.messages.last().text)
    }

    @Test
    fun `opening a conversation with a reply on its way waits for it`() {
        val recent = coach.message("u1", Role.User, "Hi", at = clock.now.minusSeconds(20))
        answers(ok(recent), ok(recent, coach.message("r1", Role.Coach, "Hello.")))
        open()
        assertEquals("Hello.", state.messages.last().text)
        assertFalse(state.awaitingReply)
    }

    @Test
    fun `an old unanswered question is not waited on`() {
        answers(ok(coach.message("u1", Role.User, "Hi", at = clock.now.minusSeconds(3600))))
        open()
        assertEquals(1, coach.fetches)
        assertFalse(state.awaitingReply)
        assertFalse(state.replyNote)
        assertTrue(state.canSend)
    }

    @Test
    fun `a reply stopped by the person is not recovered`() {
        coach.reply = listOf(CoachEvent.Token("Hands "))
        coach.replyHangs = true
        open()
        send("How do I do a push-up?")
        model.onEvent(ThreadEvent.Stop)
        settle()
        assertFalse(state.awaitingReply)
        assertEquals(1, coach.fetches)
        assertEquals("Hands ", state.messages.last().text, "what arrived stays")
        assertEquals(ThreadPhase.Ready, state.phase)
    }

    @Test
    fun `a reply stopped by the person stays stopped when the cut connection reports in`() {
        coach.replyEvents = flow {
            emit(CoachEvent.Token("Hands "))
            try {
                awaitCancellation()
            } catch (stopped: CancellationException) {
                // OkHttp reports a cancelled call as a dropped connection.
                throw CoachStreamException(cut, stopped)
            }
        }
        open()
        send("How do I do a push-up?")
        model.onEvent(ThreadEvent.Stop)
        settle()
        assertNull(state.replyError, "the person's Stop is not a failure")
        assertFalse(state.awaitingReply)
        assertEquals(1, coach.fetches)
    }

    @Test
    fun `a reply that closes without done is collected`() {
        coach.reply = listOf(CoachEvent.Token("Hands "))
        answers(ok(), ok(question, coach.message("r1", Role.Coach, "Hands under shoulders.")))
        open()
        send("How do I do a push-up?")
        assertNull(state.replyError)
        assertEquals("Hands under shoulders.", state.messages.last().text)
        assertTrue(state.messages.last().stored)
    }

    @Test
    fun `a refresh asked before a reply that has since ended is dropped`() {
        var held = CompletableDeferred<Unit>().apply { complete(Unit) }
        val slow =
            object : CoachRepository by coach {
                override suspend fun conversation(id: String, before: String?) =
                    held.await().let { coach.conversation(id, before) }
            }
        coach.reply = listOf(CoachEvent.Token("Hi."), CoachEvent.Done("r1"))
        answers(ok(), ok())
        open(slow)
        held = CompletableDeferred()
        model.onEvent(ThreadEvent.Refresh)
        settle()
        val stale = held
        held = CompletableDeferred<Unit>().apply { complete(Unit) }
        send("Hello")
        stale.complete(Unit)
        settle()
        assertEquals(listOf("Hello", "Hi."), state.messages.map { it.text }, "the stale empty page is not shown")
    }

    @Test
    fun `signing out while collecting a reply stops without a note`() {
        coach.replyFailure = cut
        answers(ok(), Outcome.Err(AppError.SignedOut))
        open()
        send("Hi")
        assertFalse(state.replyNote)
        assertEquals(2, coach.fetches, "no more asking once signed out")
    }

    @Test
    fun `a file the server finds too large says so`() {
        coach.upload = Outcome.Err(AppError.Server(413, "That file is larger than 8 MB.", null))
        open()
        model.onEvent(ThreadEvent.Attach(pdf.copy(size = -1)))
        settle()
        assertEquals(AttachmentProblem.TooLarge, state.attachmentError)
    }

    // Android only

    @Test
    fun `a stream silent when the app comes back is collected`() {
        coach.reply = listOf(CoachEvent.Token("Let me think. "))
        coach.replyHangs = true
        answers(ok(), ok(question, coach.message("r1", Role.Coach, "Let me think. Start easy.")))
        open()
        send("Go slow")
        clock.now = clock.now.plusSeconds(5)
        model.onEvent(ThreadEvent.Background)
        clock.now = clock.now.plusMillis(ReplyRecovery.IDLE_AT_FOREGROUND_MS)
        model.onEvent(ThreadEvent.Foreground)
        settle()

        assertNull(state.replyError)
        assertFalse(state.awaitingReply)
        assertEquals("Let me think. Start easy.", state.messages.last().text)
        assertEquals(ThreadPhase.Ready, state.phase)
    }

    @Test
    fun `a status line keeps the stream alive`() {
        val events = Channel<CoachEvent>(Channel.UNLIMITED)
        coach.replyEvents = events.consumeAsFlow()
        open()
        send("How do I squat?")
        events.trySend(CoachEvent.Token("Looking. "))
        settle()
        model.onEvent(ThreadEvent.Background)
        clock.now = clock.now.plusSeconds(10)
        events.trySend(CoachEvent.Working)
        settle()
        clock.now = clock.now.plusSeconds(6)
        model.onEvent(ThreadEvent.Foreground)
        settle()
        assertEquals(ThreadPhase.Replying, state.phase, "16 s since the words, 6 s since the status line")
        assertEquals(1, coach.fetches)
    }

    @Test
    fun `a quick stop during a quiet tool round does not cut the reply`() {
        coach.reply = listOf(CoachEvent.Token("Looking. "))
        coach.replyHangs = true
        open()
        send("How do I squat?")
        clock.now = clock.now.plusSeconds(20)
        model.onEvent(ThreadEvent.Background)
        clock.now = clock.now.plusSeconds(1)
        model.onEvent(ThreadEvent.Foreground)
        settle()
        assertEquals(ThreadPhase.Replying, state.phase, "a rotation or a picker is not the app frozen")
        assertEquals(1, coach.fetches)
    }

    @Test
    fun `the thread shows its cached page before the network answers`() {
        coach.cached.value = Cached(coach.detail(coach.message("r1", Role.Coach, "Stored earlier.")), clock.now)
        val gate = CompletableDeferred<Unit>()
        open(slowCoach(gate))
        assertEquals(listOf("Stored earlier."), state.messages.map { it.text })
        assertEquals(ThreadPhase.Loading, state.phase)
        assertFalse(state.canSend, "nothing goes before the server answers")
        gate.complete(Unit)
        settle()
        assertEquals(ThreadPhase.Ready, state.phase)
    }

    @Test
    fun `a cached approval cannot be answered before the thread loads`() {
        coach.cached.value = Cached(coach.detail(question, approval = planApproval), clock.now)
        answers(ok(question))
        val gate = CompletableDeferred<Unit>()
        open(slowCoach(gate))
        assertEquals(planApproval, state.pendingApproval)
        model.onEvent(ThreadEvent.Decide(approve = true))
        settle()
        assertTrue(coach.decisions.isEmpty())
        gate.complete(Unit)
        settle()
        assertNull(state.pendingApproval, "the server's answer decides")
    }

    @Test
    fun `a failed load over a cached page keeps it with a staleness line`() {
        coach.cached.value = Cached(coach.detail(question, approval = planApproval), clock.now)
        answers(Outcome.Err(AppError.Network(interrupted = false)))
        open()
        assertEquals(ThreadPhase.Ready, state.phase)
        assertEquals(AppError.Network(interrupted = false), state.loadError)
        assertEquals(listOf(question.text), state.messages.map { it.text })
        assertNull(state.pendingApproval, "a cached approval is not live")
        model.onEvent(ThreadEvent.Decide(approve = true))
        settle()
        assertTrue(coach.decisions.isEmpty())
    }

    @Test
    fun `a refresh answering after a reply started is dropped`() {
        val gate = CompletableDeferred<Unit>()
        gate.complete(Unit)
        var held: CompletableDeferred<Unit> = gate
        val slow =
            object : CoachRepository by coach {
                override suspend fun conversation(id: String, before: String?) =
                    held.await().let { coach.conversation(id, before) }
            }
        coach.reply = listOf(CoachEvent.Token("Hands under shoulders."))
        coach.replyHangs = true
        answers(ok(), Outcome.Ok(coach.detail(question, awaitingResume = true)))
        open(slow)
        held = CompletableDeferred()
        model.onEvent(ThreadEvent.Refresh)
        settle()
        send("How do I do a push-up?")
        held.complete(Unit)
        settle()
        assertEquals(0, coach.resumes, "no second stream over the live one")
        assertEquals("Hands under shoulders.", state.messages.last().text, "the streaming reply is still there")
        assertEquals(ThreadPhase.Replying, state.phase)
    }

    @Test
    fun `a failed first load with nothing stored fails, and Try Again loads`() {
        answers(Outcome.Err(AppError.Network(interrupted = false)), ok(coach.message("r1", Role.Coach, "Hello.")))
        open()
        assertEquals(ThreadPhase.Failed(AppError.Network(interrupted = false)), state.phase)
        model.onEvent(ThreadEvent.Refresh)
        settle()
        assertEquals(ThreadPhase.Ready, state.phase)
        assertEquals("Hello.", state.messages.single().text)
    }

    @Test
    fun `a reply that ends stores the newest page again`() {
        coach.reply = listOf(CoachEvent.Token("Hi."), CoachEvent.Done("r1"))
        open()
        send("Hello")
        assertEquals(2, coach.fetches, "opened, then fetched again once the reply ended")
        assertEquals(listOf("Hello", "Hi."), state.messages.map { it.text }, "the screen keeps what it shows")
    }

    @Test
    fun `the composer survives process death`() {
        open()
        model.onEvent(ThreadEvent.ComposerChanged("Half a thought"))
        open(handle = SavedStateHandle(saved.keys().associateWith { saved.get<Any?>(it) }))
        assertEquals("Half a thought", state.composer)
    }

    private val pdf = PickedFile("content://picked/1", "dieta.pdf", "application/pdf", size = 4)
}
