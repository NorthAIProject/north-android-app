package com.fernandocorreia.khepri.feature.coach.domain.model

import com.fernandocorreia.khepri.core.model.AppError
import java.time.Duration
import java.time.Instant

/**
 * How a conversation collects a reply the app stopped hearing (iOS `ReplyRecovery`). The server keeps writing a reply,
 * and keeps running approved tools, after the app hangs up, and stores what they produce; leaving the app mid-reply
 * cuts the connection, and the reply is then fetched with the conversation rather than shown as a failure.
 */
object ReplyRecovery {
    /** Every 2 s, 30 times. Attempts, not a deadline: time in the background does not use them up. */
    const val POLL_MS: Long = 2_000L
    const val ATTEMPTS: Int = 30

    /** Back in the foreground with no event (status included) for this long, the stream is treated as cut. */
    const val IDLE_AT_FOREGROUND_MS: Long = 15_000L

    /** How recent an unanswered last message must be to mean the reply is still being written. */
    val IN_FLIGHT_WINDOW: Duration = Duration.ofMinutes(10)

    /** The last word is the person's and recent: the server is most likely still writing the reply. */
    fun replyInFlight(detail: ConversationDetail, now: Instant): Boolean {
        val last = detail.messages.lastOrNull()
        return detail.pendingApproval == null &&
            last?.role == Role.User &&
            Duration.between(last.createdAt, now) < IN_FLIGHT_WINDOW
    }

    /**
     * Whether the stored conversation still lacks what is owed. Approved tools still running keep their approval open
     * on the server; otherwise a question for the person, or any last word but theirs, ends the wait.
     */
    fun stillOwed(detail: ConversationDetail, waitingOnTools: Boolean): Boolean =
        if (detail.pendingApproval != null) waitingOnTools else detail.messages.lastOrNull()?.role == Role.User

    /**
     * Whether a failure is the connection being cut (the app frozen in the background, a lock, a moment without signal)
     * rather than the coach failing. The person's own Stop is never one.
     */
    fun isInterruption(error: AppError, stoppedByPerson: Boolean): Boolean =
        !stoppedByPerson && error is AppError.Network && error.interrupted
}
