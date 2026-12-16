package com.fernandocorreia.khepri.feature.coach.domain.model

import com.fernandocorreia.khepri.core.model.AppError

/** What a reply or resume stream says, in order. [Done] is always last; the stream ends with it. */
sealed interface CoachEvent {
    data class Token(val text: String) : CoachEvent

    data class Exercises(val slugs: List<String>) : CoachEvent

    /** A status line: the server is running tools. Nothing to show (iOS shows none); it says the stream is alive. */
    data object Working : CoachEvent

    /** The turn stopped to ask; the reply continues through resume after the decision. */
    data class Approval(val approval: ToolApproval) : CoachEvent

    /** The coach could not answer; [message] is the server's, ready to show. */
    data class Failed(val message: String) : CoachEvent

    /** [messageId] is the stored reply's, null when the turn stopped for approval. */
    data class Done(val messageId: String?) : CoachEvent
}

/** A reply or resume stream that could not start or broke. */
class CoachStreamException(val error: AppError, cause: Throwable? = null) : Exception(cause)
