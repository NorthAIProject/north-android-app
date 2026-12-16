package com.fernandocorreia.khepri.feature.coach.ui.thread

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.coach.domain.model.CoachEvent
import com.fernandocorreia.khepri.feature.coach.domain.model.CoachStreamException
import com.fernandocorreia.khepri.feature.coach.domain.model.ReplyRecovery
import com.fernandocorreia.khepri.feature.coach.domain.model.Role
import com.fernandocorreia.khepri.feature.coach.domain.repository.CoachRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.flow.flow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Ported by name from iOS `ConversationRecoveryTests`, plus the Android-only cases (cache, idle cut, grace). */
internal class ThreadRecoveryTest : ThreadViewModelHarness() {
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
        attach(pdf.copy(size = -1))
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
    fun `a stream kept alive by a grace through the absence is left to finish`() {
        coach.reply = listOf(CoachEvent.Token("Let me think. "))
        coach.replyHangs = true
        open()
        send("Go slow")
        grace.heldFrom = clock.now
        clock.now = clock.now.plusSeconds(5)
        model.onEvent(ThreadEvent.Background)
        clock.now = clock.now.plusMillis(ReplyRecovery.IDLE_AT_FOREGROUND_MS)
        model.onEvent(ThreadEvent.Foreground)
        settle()
        assertEquals(ThreadPhase.Replying, state.phase, "the process ran on, so the stream is alive")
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
    fun `a cached page painted before a failed load says when it was stored`() {
        val storedAt = clock.now.minusSeconds(3600)
        coach.cached.value = Cached(coach.detail(question), storedAt)
        answers(Outcome.Err(AppError.Network(interrupted = false)))
        val gate = CompletableDeferred<Unit>()
        open(slowCoach(gate))
        assertEquals(listOf(question.text), state.messages.map { it.text }, "painted from the cache first")
        gate.complete(Unit)
        settle()
        assertEquals(storedAt, state.stale?.fetchedAt)
    }

    @Test
    fun `a failed load over a cached page keeps it with a staleness line`() {
        coach.cached.value = Cached(coach.detail(question, approval = planApproval), clock.now)
        answers(Outcome.Err(AppError.Network(interrupted = false)))
        open()
        assertEquals(ThreadPhase.Ready, state.phase)
        assertEquals(true, state.stale?.offline)
        assertEquals(clock.now, state.stale?.fetchedAt, "the line says when the page was fetched")
        assertEquals(listOf(question.text), state.messages.map { it.text })
        assertNull(state.pendingApproval, "a cached approval is not live")
        model.onEvent(ThreadEvent.Decide(approve = true))
        settle()
        assertTrue(coach.decisions.isEmpty())
    }

    @Test
    fun `a pull to refresh spins until the server answers, and a failed one says how old the page is`() {
        var held = CompletableDeferred<Unit>().apply { complete(Unit) }
        val slow =
            object : CoachRepository by coach {
                override suspend fun conversation(id: String, before: String?) =
                    held.await().let { coach.conversation(id, before) }
            }
        answers(ok(question), Outcome.Err(AppError.Server(500, null, null)))
        open(slow)
        val fetched = clock.now
        held = CompletableDeferred()
        clock.now = clock.now.plusSeconds(300)
        model.onEvent(ThreadEvent.Refresh)
        settle()
        assertTrue(state.refreshing)
        held.complete(Unit)
        settle()
        assertFalse(state.refreshing)
        assertEquals(false, state.stale?.offline, "not offline: the server failed")
        assertEquals(fetched, state.stale?.fetchedAt, "the page is the one fetched at open")
        assertEquals(listOf(question.text), state.messages.map { it.text }, "a failed refresh keeps the page")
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
}
