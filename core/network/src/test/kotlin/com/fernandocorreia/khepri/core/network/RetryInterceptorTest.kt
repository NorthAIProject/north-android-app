package com.fernandocorreia.khepri.core.network

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import mockwebserver3.MockWebServer
import mockwebserver3.SocketEffect.CloseSocket
import okhttp3.ConnectionPool
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class RetryInterceptorTest {
    private val server = MockWebServer()
    private var pauses = 0
    private val pool = ConnectionPool()
    private val client = client(RetryInterceptor(pool) { pauses++ }).newBuilder().connectionPool(pool).build()

    @BeforeEach fun start() = server.start()

    @AfterEach fun stop() = server.close()

    @Test
    fun `GET is retried once after a dropped connection`() {
        server.enqueue(dropped())
        server.enqueue(ok())
        assertEquals(200, client.call(server, "GET", "/api/v1/today").use { it.code })
        assertEquals(2, server.requestCount)
        assertEquals(1, pauses)
    }

    @Test
    fun `the retry opens a new connection when every idle one died while the app was away`() {
        // Two calls at once leave two connections in the pool; the server then hangs up on both.
        repeat(2) {
            server.enqueue(
                ok().newBuilder().headersDelay(300, TimeUnit.MILLISECONDS).onResponseEnd(CloseSocket()).build()
            )
        }
        val first = thread { client.call(server, "GET", "/api/v1/today").close() }
        client.call(server, "GET", "/api/v1/day").close()
        first.join()
        assertEquals(2, pool.idleConnectionCount())
        server.enqueue(ok())
        assertEquals(200, client.call(server, "GET", "/api/v1/conversations").use { it.code })
    }

    @Test
    fun `GET is not retried twice`() {
        server.enqueue(dropped())
        server.enqueue(dropped())
        server.enqueue(ok())
        assertThrows<IOException> { client.call(server, "GET", "/api/v1/today") }
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `POST is never retried`() {
        server.enqueue(dropped())
        server.enqueue(ok())
        assertThrows<IOException> { client.call(server, "POST", "/api/v1/checkins") }
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `an event stream is never retried`() {
        server.enqueue(dropped())
        server.enqueue(ok())
        assertThrows<IOException> { client.call(server, "GET", "/api/v1/crews/x/live", accept = "text/event-stream") }
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `an archive is never retried`() {
        server.enqueue(dropped())
        server.enqueue(ok())
        assertThrows<IOException> { client.call(server, "GET", "/api/v1/account/export", accept = "application/zip") }
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `a 500 is not retried`() {
        server.enqueue(status(500))
        server.enqueue(ok())
        assertEquals(500, client.call(server, "GET", "/api/v1/today").use { it.code })
        assertEquals(1, server.requestCount)
    }
}
