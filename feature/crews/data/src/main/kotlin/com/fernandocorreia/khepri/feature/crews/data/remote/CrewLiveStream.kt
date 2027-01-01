package com.fernandocorreia.khepri.feature.crews.data.remote

import com.fernandocorreia.khepri.core.api.ApiJson
import com.fernandocorreia.khepri.core.api.model.CrewLiveEventDto
import com.fernandocorreia.khepri.core.common.ApiBaseUrl
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.network.sse.SseClient
import com.fernandocorreia.khepri.core.network.sse.SseException
import com.fernandocorreia.khepri.core.network.sse.SseSignal
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewLiveEvent
import java.time.Duration
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request

/** When a crew's stream is given up on, and how long it waits before each next try; the last wait repeats. */
internal data class LivePace(val silence: Duration, val waitsMs: List<Long>)

/**
 * iOS `CrewLiveStream`: the crew's server-sent events, hand-written because the generated client cannot read them. It
 * connects again whenever it ends, until it is cancelled or the server refuses it.
 */
internal class CrewLiveStream(private val sse: SseClient, baseUrl: String, private val pace: LivePace) {
    @Inject constructor(sse: SseClient, @ApiBaseUrl baseUrl: String) : this(sse, baseUrl, USUAL)

    private val api: HttpUrl = baseUrl.toHttpUrl().newBuilder().addPathSegments("api/v1").build()

    fun events(crewId: String): Flow<CrewLiveEvent> = flow {
        val url = api.newBuilder().addPathSegment("crews").addPathSegment(crewId).addPathSegment("live").build()
        val request = Request.Builder().url(url).build()
        var tries = 0
        while (true) {
            if (!follow(request) { tries = 0 }) break
            delay(pace.waitsMs[tries.coerceAtMost(pace.waitsMs.lastIndex)])
            tries++
        }
        emit(CrewLiveEvent.Removed(null))
    }

    /**
     * One connection, from [onOpened] to its end. False when the server refuses it: another try would change nothing.
     */
    private suspend fun FlowCollector<CrewLiveEvent>.follow(request: Request, onOpened: () -> Unit): Boolean =
        try {
            sse.signals(request, pace.silence).collect { signal ->
                when (signal) {
                    SseSignal.Opened -> {
                        onOpened()
                        emit(CrewLiveEvent.Connected)
                    }
                    is SseSignal.Event -> decode(signal.event.data)?.let { emit(it) }
                }
            }
            true
        } catch (dropped: SseException) {
            dropped.error !is AppError.NotFound && dropped.error !is AppError.Refused
        }

    internal companion object {
        /** The server pings every 20 s. */
        private val USUAL = LivePace(Duration.ofSeconds(45), listOf(1_000L, 2_000L, 5_000L, 10_000L))

        /** Null for a kind this version does not know, and for what it cannot read. */
        fun decode(data: String): CrewLiveEvent? {
            val event =
                try {
                    ApiJson.default.decodeFromString(CrewLiveEventDto.serializer(), data)
                } catch (expected: IllegalArgumentException) {
                    return null
                }
            return when (event.type) {
                "message" -> event.channelId?.let { id -> event.seq?.let { CrewLiveEvent.Posted(id, it) } }
                "update" -> event.messageId?.let(CrewLiveEvent::Changed)
                "channels" -> CrewLiveEvent.Channels
                "removed" -> CrewLiveEvent.Removed(event.userId)
                "resync" -> CrewLiveEvent.Resync
                else -> null
            }
        }
    }
}
