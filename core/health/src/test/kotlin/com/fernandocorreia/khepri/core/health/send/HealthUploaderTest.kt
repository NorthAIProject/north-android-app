package com.fernandocorreia.khepri.core.health.send

import com.fernandocorreia.khepri.core.api.endpoint.HealthApi
import com.fernandocorreia.khepri.core.health.read.DailyMetric
import com.fernandocorreia.khepri.core.health.read.HealthSnapshot
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DailyAmount
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** The two calls as they leave the phone. The server takes a request that names no source for Apple Health's. */
class HealthUploaderTest {
    private val server = MockWebServer()
    private lateinit var uploader: HealthUploader

    @BeforeEach
    fun start() {
        server.start()
        val client = OkHttpClient.Builder().retryOnConnectionFailure(false).build()
        uploader = HealthUploader(khepriRetrofit(server.url("/").toString(), client).create(HealthApi::class.java))
    }

    @AfterEach fun stop() = server.close()

    @Test
    fun `a batch names Health Connect and holds only fields the server knows`() = runTest {
        server.enqueue(
            MockResponse.Builder()
                .addHeader("Content-Type", "application/json")
                .body("""{"readings":1240,"workouts":3}""")
                .build()
        )
        val day = LocalDate.of(2026, 9, 20)
        val snapshot = HealthSnapshot(mapOf(DailyMetric.Steps to listOf(DailyAmount(day, 8421.0))))
        val sent = uploader.send(HealthPayload.requests(snapshot, ZoneOffset.UTC).single())
        assertEquals(Outcome.Ok(Sent(1240, 3)), sent)
        val request = server.takeRequest()
        assertEquals("POST /api/v1/health/samples", "${request.method} ${request.url.encodedPath}")
        assertEquals(
            Json.parseToJsonElement(
                """{"source":"health_connect","workouts":[],"readings":[{"metric":"steps","value":8421.0,"unit":"count",
                "startedAt":"2026-09-20T00:00:00.000Z","endedAt":"2026-09-21T00:00:00.000Z"}]}"""
            ),
            Json.parseToJsonElement(request.body?.utf8().orEmpty()),
        )
    }

    @Test
    fun `deleting names Health Connect, so what an iPhone sent stays`() = runTest {
        server.enqueue(MockResponse.Builder().code(204).build())
        assertEquals(Outcome.Ok(Unit), uploader.forget())
        val request = server.takeRequest()
        assertEquals("DELETE", request.method)
        assertEquals("/api/v1/health/samples?source=health_connect", request.target)
    }

    @Test
    fun `a server that fails says so`() = runTest {
        server.enqueue(MockResponse.Builder().code(500).build())
        val failed = uploader.forget() as Outcome.Err
        assertEquals(500, (failed.error as AppError.Server).status)
    }
}
