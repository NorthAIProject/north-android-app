package com.fernandocorreia.khepri.feature.crews.domain.model

import com.fernandocorreia.khepri.core.model.AppError

/** One channel of one crew. */
data class ChannelPlace(val crewId: String, val channelId: String)

sealed interface SendProgress {
    data object Sending : SendProgress

    /** The crew rules stand in its way: it goes once they are accepted. */
    data object NeedsRules : SendProgress

    data class Failed(val error: AppError) : SendProgress

    /** The server has it, and nobody has put it in the channel yet. */
    data class Sent(val message: CrewMessage) : SendProgress
}

/** A message you wrote that is not in its channel yet. Every try carries the same [id], so it is posted once. */
data class Outgoing(val id: String, val body: String, val replyToId: String?, val progress: SendProgress)
