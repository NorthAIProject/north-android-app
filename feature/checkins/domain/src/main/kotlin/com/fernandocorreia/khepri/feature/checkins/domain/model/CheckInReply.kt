package com.fernandocorreia.khepri.feature.checkins.domain.model

/** iOS `CheckInReplyNote`: the coach's note under today's check-in, never blank. */
data class CheckInReply(val text: String, val isPattern: Boolean)
