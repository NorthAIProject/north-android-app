package com.fernandocorreia.khepri.feature.coach.ui.header

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.coach.domain.model.CoachEvent
import com.fernandocorreia.khepri.feature.coach.ui.thread.ThreadEvent
import com.fernandocorreia.khepri.feature.coach.ui.thread.ThreadPhase
import com.fernandocorreia.khepri.feature.coach.ui.thread.ThreadViewModelHarness
import kotlinx.coroutines.CompletableDeferred
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** iOS `CoachActivityTests`; the done flash itself is the ViewModel's `ReplyDone` (see `ThreadViewModelTest`). */
internal class CoachActivityTest : ThreadViewModelHarness() {
    private fun status(activity: CoachActivity) = activity.status

    @Test
    fun `each state has its mood and status`() {
        val ready = ThreadPhase.Ready
        assertEquals(CoachActivity.Ready, CoachActivity.resolve(ready))
        assertEquals(
            CoachActivity(CoachMood.Working, R.string.is_catching_up),
            CoachActivity.resolve(ThreadPhase.Loading),
        )
        assertEquals(
            CoachActivity(CoachMood.Working, R.string.is_thinking),
            CoachActivity.resolve(ThreadPhase.Replying),
        )
        assertEquals(
            CoachActivity(CoachMood.Working, R.string.is_writing),
            CoachActivity.resolve(ThreadPhase.Replying, hasReplyText = true),
        )
        assertEquals(
            CoachActivity(CoachMood.Idle, R.string.needs_your_ok),
            CoachActivity.resolve(ready, awaitingApproval = true),
        )
        assertEquals(
            CoachActivity(CoachMood.Working, R.string.is_on_it),
            CoachActivity.resolve(ready, awaitingApproval = true, deciding = true),
        )
        assertEquals(
            CoachActivity(CoachMood.Working, R.string.is_still_thinking),
            CoachActivity.resolve(ready, stillThinking = true),
        )
        assertEquals(CoachActivity(CoachMood.Celebrating, R.string.is_done), CoachActivity.resolve(ready, done = true))
        assertEquals(
            CoachActivity(CoachMood.Listening, R.string.is_listening),
            CoachActivity.resolve(ready, listening = true),
        )
        assertEquals(
            CoachActivity(CoachMood.Idle, R.string.hit_a_snag),
            CoachActivity.resolve(ready, replyFailed = true),
        )
        assertEquals(
            CoachActivity(CoachMood.Idle, R.string.hit_a_snag),
            CoachActivity.resolve(ThreadPhase.Failed(AppError.Network(interrupted = false))),
        )
        assertEquals(
            CoachActivity(CoachMood.Idle, R.string.finished_this_reflection),
            CoachActivity.resolve(ready, ended = true),
        )
    }

    @Test
    fun `a reply being written outranks everything else`() {
        val writing =
            CoachActivity.resolve(
                ThreadPhase.Replying,
                awaitingApproval = true,
                replyFailed = true,
                done = true,
                listening = true,
            )
        assertEquals(R.string.is_thinking, status(writing))
        assertEquals(
            R.string.needs_your_ok,
            status(CoachActivity.resolve(ThreadPhase.Ready, awaitingApproval = true, listening = true)),
        )
        assertEquals(
            CoachMood.Listening,
            CoachActivity.resolve(ThreadPhase.Ready, replyFailed = true, listening = true).mood,
        )
    }

    @Test
    fun `the thread drives the header from thinking to writing`() {
        val gate = CompletableDeferred<Unit>()
        open(slowCoach(gate))
        assertEquals(R.string.is_catching_up, status(CoachActivity.resolve(state, done = false)))
        gate.complete(Unit)
        settle()
        assertEquals(CoachActivity.Ready, CoachActivity.resolve(state, done = false))

        coach.reply = emptyList()
        coach.replyHangs = true
        send("How do I do a push-up?")
        assertEquals(R.string.is_thinking, status(CoachActivity.resolve(state, done = false)))

        model.onEvent(ThreadEvent.Stop)
        settle()
        coach.reply = listOf(CoachEvent.Token("Hands under "))
        send("How do I do a push-up?")
        assertEquals(R.string.is_writing, status(CoachActivity.resolve(state, done = false)))
        model.onEvent(ThreadEvent.Stop)
        settle()
        coach.replyHangs = false
        coach.reply = listOf(CoachEvent.Token("Hands under "), CoachEvent.Done("stored-1"))
        send("And again?")
        assertEquals(CoachActivity.Ready, CoachActivity.resolve(state, done = false))
    }
}
