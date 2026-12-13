package com.fernandocorreia.khepri.feature.coach.data.remote

import com.fernandocorreia.khepri.core.api.ApiJson
import com.fernandocorreia.khepri.core.api.model.ReplyRequestDto
import com.fernandocorreia.khepri.core.common.ApiBaseUrl
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.network.sse.SseClient
import com.fernandocorreia.khepri.core.network.sse.SseException
import com.fernandocorreia.khepri.feature.coach.domain.model.CoachEvent
import com.fernandocorreia.khepri.feature.coach.domain.model.CoachStreamException
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.transformWhile
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * The reply and resume event streams, hand-written: the generated client cannot read them. On the streaming client (no
 * read timeout); never retried. Each flow ends after `done` and fails with [CoachStreamException].
 */
internal class CoachStreams @Inject constructor(private val sse: SseClient, @ApiBaseUrl baseUrl: String) {
    private val api: HttpUrl = baseUrl.toHttpUrl().newBuilder().addPathSegments("api/v1").build()

    fun reply(id: String, request: ReplyRequestDto): Flow<CoachEvent> {
        val body = ApiJson.default.encodeToString(ReplyRequestDto.serializer(), request).toRequestBody(JSON)
        return events(post(id, "reply", body))
    }

    fun resume(id: String): Flow<CoachEvent> = events(post(id, "resume", ByteArray(0).toRequestBody()))

    private fun post(id: String, action: String, body: RequestBody): Request =
        Request.Builder()
            .url(api.newBuilder().addPathSegment("conversations").addPathSegment(id).addPathSegment(action).build())
            .post(body)
            .build()

    private fun events(request: Request): Flow<CoachEvent> =
        sse.events(request)
            .mapNotNull(CoachEventDecoder::decode)
            .transformWhile { event ->
                emit(event)
                event !is CoachEvent.Done
            }
            .catch { e ->
                throw when (e) {
                    is SseException -> CoachStreamException(e.error, e)
                    // A frame it cannot read (SerializationException is one).
                    is IllegalArgumentException -> CoachStreamException(AppError.InvalidResponse, e)
                    else -> e
                }
            }

    private companion object {
        val JSON = "application/json".toMediaType()
    }
}
