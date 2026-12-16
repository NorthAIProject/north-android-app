package com.fernandocorreia.khepri.feature.coach.ui.header

import androidx.annotation.StringRes
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.coach.domain.model.Role
import com.fernandocorreia.khepri.feature.coach.ui.thread.ThreadPhase
import com.fernandocorreia.khepri.feature.coach.ui.thread.ThreadUiState

/** What the ring around the coach's mark shows. There is one piece of art; the mood is the ring. */
enum class CoachMood {
    Idle,
    Listening,
    Working,
    Celebrating,
}

/** The header's ring and the status line under the coach's name (iOS `CoachActivity`). */
data class CoachActivity(val mood: CoachMood, @param:StringRes val status: Int) {
    companion object {
        val Ready = CoachActivity(CoachMood.Idle, R.string.ready)
        val CatchingUp = CoachActivity(CoachMood.Working, R.string.is_catching_up)

        /** How long the header says "is done" after a reply ends by itself. */
        const val DONE_FLASH_MS = 1_200L

        /**
         * Precedence, as iOS: loading, a reply being written, an answered question still running, a reply the app lost
         * track of, a question for the person, the done flash, the composer listening, a failed reply, an ended
         * reflection, then Ready.
         */
        @Suppress("LongParameterList", "CyclomaticComplexMethod") // iOS's own inputs, in its order.
        fun resolve(
            phase: ThreadPhase,
            hasReplyText: Boolean = false,
            awaitingApproval: Boolean = false,
            deciding: Boolean = false,
            stillThinking: Boolean = false,
            replyFailed: Boolean = false,
            ended: Boolean = false,
            done: Boolean = false,
            listening: Boolean = false,
        ): CoachActivity =
            when {
                phase == ThreadPhase.Loading -> CatchingUp
                phase is ThreadPhase.Failed -> CoachActivity(CoachMood.Idle, R.string.hit_a_snag)
                phase == ThreadPhase.Replying ->
                    CoachActivity(CoachMood.Working, if (hasReplyText) R.string.is_writing else R.string.is_thinking)
                // Said yes: the write is running, so stop asking for the OK.
                deciding -> CoachActivity(CoachMood.Working, R.string.is_on_it)
                // The connection dropped mid-reply; the server is still writing it.
                stillThinking -> CoachActivity(CoachMood.Working, R.string.is_still_thinking)
                awaitingApproval -> CoachActivity(CoachMood.Idle, R.string.needs_your_ok)
                done -> CoachActivity(CoachMood.Celebrating, R.string.is_done)
                listening -> CoachActivity(CoachMood.Listening, R.string.is_listening)
                replyFailed -> CoachActivity(CoachMood.Idle, R.string.hit_a_snag)
                ended -> CoachActivity(CoachMood.Idle, R.string.finished_this_reflection)
                else -> Ready
            }

        /** The header for a thread as its ViewModel has it now; [done] is the screen's flash. */
        fun resolve(state: ThreadUiState, done: Boolean, listening: Boolean = false): CoachActivity {
            val reply = state.messages.lastOrNull()?.takeIf { it.role == Role.Coach && it.streaming }
            return resolve(
                phase = state.phase,
                hasReplyText = !reply?.text.isNullOrEmpty(),
                awaitingApproval = state.pendingApproval != null,
                deciding = state.deciding,
                stillThinking = state.awaitingReply,
                replyFailed = state.replyError != null,
                ended = state.ended,
                done = done,
                listening = listening,
            )
        }
    }
}
