package com.fernandocorreia.khepri.feature.coach.ui.thread

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.coach.domain.model.CoachEvent
import com.fernandocorreia.khepri.feature.coach.domain.model.ReplyRecovery
import com.fernandocorreia.khepri.feature.coach.domain.model.Role
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.job
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * What a thread left with Back still does, as iOS, whose reply and decision tasks outlive the view: the server needs
 * the app to ask for an approval's reply, and a message still being sent would be lost.
 */
internal class ThreadLeavingTest : ThreadViewModelHarness() {
    private val work
        get() = account.coroutineContext.job.children.filter { it.isActive }.toList()

    @Test
    fun `Allow, then Back, and the reply is still asked for`() {
        coach.reply = listOf(CoachEvent.Approval(planApproval), CoachEvent.Done(null))
        coach.resume = listOf(CoachEvent.Token("Your plan is ready."), CoachEvent.Done("r2"))
        coach.decisionGate = CompletableDeferred()
        answers(ok())
        open()
        send("Make me a plan")
        model.onEvent(ThreadEvent.Decide(approve = true))
        settle()
        leave()
        assertEquals(0, coach.resumes)

        coach.decisionGate?.complete(Unit)
        settle()
        assertEquals(1, coach.resumes)
        assertEquals(emptyList<Any>(), work, "the store's work ends with the reply")
    }

    @Test
    fun `Send, then Back, and the message still goes and its reply is written`() {
        val gate = CompletableDeferred<Unit>()
        var finished = false
        coach.replyEvents =
            flow<CoachEvent> {
                    gate.await()
                    emit(CoachEvent.Token("Rest 90 s."))
                    emit(CoachEvent.Done("r1"))
                }
                .onCompletion { finished = it == null }
        answers(ok())
        open()
        send("How much rest")
        leave()

        val fetched = coach.fetches
        gate.complete(Unit)
        settle()
        assertEquals(listOf("How much rest"), coach.sent)
        assertTrue(finished, "collected to the end, not cancelled")
        assertTrue(coach.fetches > fetched, "the stored page is fetched again, for the next open")
        assertEquals(emptyList<Any>(), work)
    }

    @Test
    fun `Back with nothing under way stops everything at once`() {
        answers(ok())
        open()
        leave()
        assertEquals(emptyList<Any>(), work)
    }

    @Test
    fun `a reply going on after Back stops at sign-out`() {
        var ended = false
        coach.replyEvents = flow<CoachEvent> { awaitCancellation() }.onCompletion { ended = true }
        answers(ok())
        open()
        send("How much rest")
        leave()
        assertFalse(ended)

        account.coroutineContext.job.children.forEach { it.cancel() }
        settle()
        assertTrue(ended)
    }

    @Test
    fun `an Allow answered 409 in the background, then Back, and the reply is still collected`() {
        coach.reply = listOf(CoachEvent.Approval(planApproval), CoachEvent.Done(null))
        coach.resume = listOf(CoachEvent.Token("Done."), CoachEvent.Done("r2"))
        coach.decision = Outcome.Err(AppError.Conflict("this approval is already being resolved", null))
        coach.decisionGate = CompletableDeferred()
        answers(ok(), Outcome.Ok(coach.detail(question, awaitingResume = true)))
        open()
        send("Make me a plan")
        model.onEvent(ThreadEvent.Decide(approve = true))
        settle()
        // Away when the 409 comes, so nothing polls; then Back.
        model.onEvent(ThreadEvent.Background)
        coach.decisionGate?.complete(Unit)
        settle()
        leave()

        assertEquals(1, coach.resumes)
        assertEquals(emptyList<Any>(), work, "the kept store does not wait for a return that cannot come")
    }

    @Test
    fun `a decision outlasting a long absence is collected from the server on return`() {
        coach.reply = listOf(CoachEvent.Approval(planApproval), CoachEvent.Done(null))
        coach.resume = listOf(CoachEvent.Token("Your plan is ready."), CoachEvent.Done("r2"))
        // The answer never comes back: the socket died while the app was frozen.
        coach.decisionGate = CompletableDeferred()
        answers(ok(), Outcome.Ok(coach.detail(question, awaitingResume = true)))
        open()
        send("Make me a plan")
        model.onEvent(ThreadEvent.Decide(approve = true))
        settle()
        model.onEvent(ThreadEvent.Background)
        clock.now = clock.now.plusMillis(ReplyRecovery.IDLE_AT_FOREGROUND_MS)
        model.onEvent(ThreadEvent.Foreground)
        settle()

        assertEquals(listOf(true), coach.decisions, "never sent twice")
        assertEquals(1, coach.resumes)
        assertEquals("Your plan is ready.", state.messages.last().text)
        assertFalse(state.deciding)
        assertNull(state.replyError)
    }

    @Test
    fun `Back while the server is asked about an Allow, and its reply is still collected`() {
        coach.reply = listOf(CoachEvent.Approval(planApproval), CoachEvent.Done(null))
        coach.resume = listOf(CoachEvent.Token("Your plan is ready."), CoachEvent.Done("r2"))
        coach.decision = Outcome.Err(AppError.Conflict("this approval is already being resolved", null))
        answers(
            ok(),
            // The page stored after the question's reply.
            ok(),
            Outcome.Ok(coach.detail(question, approval = planApproval)),
            Outcome.Ok(coach.detail(question, awaitingResume = true)),
        )
        open()
        send("Make me a plan")
        model.onEvent(ThreadEvent.Decide(approve = true))
        main.dispatcher.scheduler.runCurrent()
        assertEquals(Owed.Decision, state.owed, "the tools still run: the server is asked again in 2 s")
        leave()

        assertEquals(1, coach.resumes)
        assertEquals(emptyList<Any>(), work)
    }

    @Test
    fun `an Allow's own answer, back after a return, is used once`() {
        coach.reply = listOf(CoachEvent.Approval(planApproval), CoachEvent.Done(null))
        coach.resume = listOf(CoachEvent.Token("Your plan is ready."), CoachEvent.Done("r2"))
        coach.decisionGate = CompletableDeferred()
        answers(ok(), Outcome.Ok(coach.detail(question, approval = planApproval)))
        open()
        send("Make me a plan")
        model.onEvent(ThreadEvent.Decide(approve = true))
        settle()
        model.onEvent(ThreadEvent.Background)
        clock.now = clock.now.plusMillis(ReplyRecovery.IDLE_AT_FOREGROUND_MS)
        model.onEvent(ThreadEvent.Foreground)
        main.dispatcher.scheduler.runCurrent()
        assertEquals(Owed.Decision, state.owed, "the server is asked, and the tools still run")

        coach.decisionGate?.complete(Unit)
        settle()
        assertEquals(listOf(true), coach.decisions)
        assertEquals(1, coach.resumes)
        assertEquals("Your plan is ready.", state.messages.last().text)
        assertNull(state.owed)
        assertFalse(state.deciding)
        assertFalse(state.replyNote)
    }

    @Test
    fun `an Allow cut at a return is still awaited when the app leaves again before the server answers`() {
        coach.reply = listOf(CoachEvent.Approval(planApproval), CoachEvent.Done(null))
        coach.resume = listOf(CoachEvent.Token("Your plan is ready."), CoachEvent.Done("r2"))
        coach.decisionGate = CompletableDeferred()
        answers(ok(), Outcome.Ok(coach.detail(question, approval = planApproval)))
        open()
        send("Make me a plan")
        model.onEvent(ThreadEvent.Decide(approve = true))
        settle()
        model.onEvent(ThreadEvent.Background)
        clock.now = clock.now.plusMillis(ReplyRecovery.IDLE_AT_FOREGROUND_MS)
        model.onEvent(ThreadEvent.Foreground)
        main.dispatcher.scheduler.runCurrent()
        model.onEvent(ThreadEvent.Background)
        settle()
        assertTrue(state.deciding, "a paused poll is no answer: the buttons keep their progress")

        clock.now = clock.now.plusSeconds(1)
        model.onEvent(ThreadEvent.Foreground)
        main.dispatcher.scheduler.runCurrent()
        coach.decisionGate?.complete(Unit)
        settle()
        assertEquals(listOf(true), coach.decisions)
        assertEquals(1, coach.resumes)
        assertEquals("Your plan is ready.", state.messages.last().text)
        assertFalse(state.deciding)
    }

    @Test
    fun `a decision kept alive by a grace is waited on`() {
        coach.reply = listOf(CoachEvent.Approval(planApproval), CoachEvent.Done(null))
        coach.decisionGate = CompletableDeferred()
        answers(ok())
        open()
        send("Make me a plan")
        model.onEvent(ThreadEvent.Decide(approve = true))
        settle()
        val fetched = coach.fetches
        grace.heldFrom = clock.now
        model.onEvent(ThreadEvent.Background)
        clock.now = clock.now.plusMillis(ReplyRecovery.IDLE_AT_FOREGROUND_MS)
        model.onEvent(ThreadEvent.Foreground)
        settle()
        assertTrue(state.deciding)
        assertEquals(fetched, coach.fetches, "nothing asked of the server")
    }

    @Test
    fun `a resume answered 409 is collected, not shown as a failure`() {
        coach.reply = listOf(CoachEvent.Approval(planApproval), CoachEvent.Done(null))
        coach.resumeFailure = AppError.Conflict("this reply is already being written", null)
        answers(ok(), ok(question, coach.message("r2", Role.Coach, "Your plan is ready.")))
        open()
        send("Make me a plan")
        model.onEvent(ThreadEvent.Decide(approve = true))
        settle()

        assertNull(state.replyError)
        assertEquals("Your plan is ready.", state.messages.last().text)
    }

    @Test
    fun `a message refused with 409 fails, and is not waited on`() {
        coach.replyFailure = AppError.Conflict("this reflection has ended", null)
        answers(ok())
        open()
        send("One more thing")
        assertEquals(ReplyProblem.Failed(AppError.Conflict("this reflection has ended", null)), state.replyError)
        assertFalse(state.awaitingReply)
    }
}
