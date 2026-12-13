package com.fernandocorreia.khepri.feature.coach.data.remote

import com.fernandocorreia.khepri.core.api.ApiJson
import com.fernandocorreia.khepri.core.api.model.ApprovalDto
import com.fernandocorreia.khepri.core.api.model.ReplyDoneEventDto
import com.fernandocorreia.khepri.core.api.model.ReplyErrorEventDto
import com.fernandocorreia.khepri.core.api.model.ReplyExercisesEventDto
import com.fernandocorreia.khepri.core.api.model.ReplyTokenEventDto
import com.fernandocorreia.khepri.core.network.sse.SseEvent
import com.fernandocorreia.khepri.feature.coach.domain.model.CoachEvent
import kotlinx.serialization.KSerializer

/** A reply stream's frames, by event name (iOS `CoachService.decode`). */
internal object CoachEventDecoder {
    /**
     * `status` (the "is looking up exercises" line iOS does not show) is [CoachEvent.Working], read for liveness only.
     * Null for any name this build does not know, so a server that adds one does not break it. Throws
     * `SerializationException` on a frame it cannot read.
     */
    fun decode(event: SseEvent): CoachEvent? =
        when (event.name) {
            "token" -> CoachEvent.Token(read(ReplyTokenEventDto.serializer(), event).text)
            "exercises" -> CoachEvent.Exercises(read(ReplyExercisesEventDto.serializer(), event).slugs)
            "status" -> CoachEvent.Working
            "approval" -> CoachEvent.Approval(read(ApprovalDto.serializer(), event).toApproval())
            "error" -> CoachEvent.Failed(read(ReplyErrorEventDto.serializer(), event).message)
            "done" -> CoachEvent.Done(read(ReplyDoneEventDto.serializer(), event).messageId)
            else -> null
        }

    private fun <T> read(serializer: KSerializer<T>, event: SseEvent): T =
        ApiJson.default.decodeFromString(serializer, event.data)
}
