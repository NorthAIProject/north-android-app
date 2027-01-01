package com.fernandocorreia.khepri.feature.crews.data

import com.fernandocorreia.khepri.core.network.sse.SseClient
import com.fernandocorreia.khepri.feature.crews.data.remote.CrewLiveStream
import com.fernandocorreia.khepri.feature.crews.data.remote.LivePace
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewLiveEvent
import java.time.Duration
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** iOS `CrewLiveStreamTests`, and the connection that dies without a word. */
class CrewLiveStreamTest {
    private val server = MockWebServer().apply { start() }
    private val pace = LivePace(silence = Duration.ofMillis(400), waitsMs = listOf(1L, 2L))
    private val stream =
        CrewLiveStream(
            SseClient(OkHttpClient.Builder().retryOnConnectionFailure(false).build()),
            server.url("/").toString(),
            pace,
        )

    @AfterEach fun stop() = server.close()

    @Test
    fun `knows the server's signals`() {
        assertEquals(CrewLiveEvent.Posted("ch", 7), decode("message", """"channelId":"ch","seq":7"""))
        assertEquals(CrewLiveEvent.Changed("m1"), decode("update", """"messageId":"m1","channelId":"ch""""))
        assertEquals(CrewLiveEvent.Channels, decode("channels"))
        assertEquals(CrewLiveEvent.Removed("u1"), decode("removed", """"userId":"u1""""))
        assertEquals(CrewLiveEvent.Resync, decode("resync"))
    }

    @Test
    fun `a signal from a newer server, or one it cannot read, is nothing`() {
        assertNull(decode("typing"))
        assertNull(decode("message", """"channelId":"ch""""))
        assertNull(decode("update"))
        assertNull(CrewLiveStream.decode("not json"))
        assertNull(CrewLiveStream.decode(""))
    }

    @Test
    fun `every connection says so, after one that ended too`() = runBlocking {
        frames(": ping\n\n" + """data: {"type":"channels","crewId":"c1"}""" + "\n\n")
        frames(": ping\n\n")
        frames(": ping\n\n")
        assertEquals(
            listOf(CrewLiveEvent.Connected, CrewLiveEvent.Channels, CrewLiveEvent.Connected, CrewLiveEvent.Connected),
            seen(4),
        )
        val request = requireNotNull(server.takeRequest(1, TimeUnit.SECONDS))
        assertEquals("GET /api/v1/crews/c1/live", "${request.method} ${request.url.encodedPath}")
        assertEquals("text/event-stream", request.headers["Accept"])
    }

    @Test
    fun `one that falls silent is dropped and opened again`() = runBlocking {
        val ping = ": ping\n\n"
        server.enqueue(open(ping.repeat(50)).throttleBody(ping.length.toLong(), 30, TimeUnit.SECONDS).build())
        frames(ping)
        assertEquals(listOf(CrewLiveEvent.Connected, CrewLiveEvent.Connected), seen(2))
    }

    @Test
    fun `a server that fails is asked again`() = runBlocking {
        server.enqueue(MockResponse.Builder().code(503).build())
        frames(": ping\n\n")
        assertEquals(listOf(CrewLiveEvent.Connected), seen(1))
    }

    @Test
    fun `a refused stream ends as removed`() = runBlocking {
        server.enqueue(MockResponse.Builder().code(404).build())
        assertEquals(
            listOf(CrewLiveEvent.Removed(null)),
            withTimeout(LIMIT_MS) { stream.events("c1").toList() },
        )
    }

    private suspend fun seen(count: Int) = withTimeout(LIMIT_MS) { stream.events("c1").take(count).toList() }

    private fun decode(type: String, fields: String = "\"x\":1") =
        CrewLiveStream.decode("""{"type":"$type","crewId":"c1",$fields}""")

    private fun open(body: String) =
        MockResponse.Builder().code(200).setHeader("Content-Type", "text/event-stream").body(body)

    private fun frames(body: String) = server.enqueue(open(body).build())

    private companion object {
        const val LIMIT_MS = 10_000L
    }
}
