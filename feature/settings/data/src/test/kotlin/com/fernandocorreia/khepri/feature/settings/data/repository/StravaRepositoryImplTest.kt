package com.fernandocorreia.khepri.feature.settings.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.FitnessApi
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import com.fernandocorreia.khepri.feature.settings.domain.model.StravaStatus
import java.time.Instant
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class StravaRepositoryImplTest {
    private val server = MockWebServer()
    private lateinit var strava: StravaRepositoryImpl

    @BeforeEach
    fun start() {
        server.start()
        val client = OkHttpClient.Builder().retryOnConnectionFailure(false).build()
        strava = StravaRepositoryImpl(khepriRetrofit(server.url("/").toString(), client).create(FitnessApi::class.java))
    }

    @AfterEach fun stop() = server.close()

    private fun answer(body: String) =
        server.enqueue(MockResponse.Builder().addHeader("Content-Type", "application/json").body(body).build())

    private fun empty(code: Int) = server.enqueue(MockResponse.Builder().code(code).build())

    private fun golden(name: String): String =
        requireNotNull(javaClass.getResource("/$name.golden.json")) { name }.readText()

    private fun sent(): String = server.takeRequest().let { "${it.method} ${it.url.encodedPath}" }

    @Test
    fun `the status reads, and a blank sync error reads as none`() = runTest {
        val synced = Instant.parse("2026-09-24T06:30:00Z")
        answer(golden("strava-status"))
        assertEquals(
            Outcome.Ok(StravaStatus(configured = true, connected = true, syncPending = false, lastSyncedAt = synced)),
            strava.strava(),
        )
        assertEquals("GET /api/v1/fitness/strava", sent())
        answer("""{"configured":true,"connected":false,"syncPending":false,"unavailable":true,"lastSyncError":""}""")
        assertEquals(
            Outcome.Ok(StravaStatus(configured = true, connected = false, syncPending = false, unavailable = true)),
            strava.strava(),
        )
    }

    @Test
    fun `connecting reads the sign-in address, and only an https one`() = runTest {
        answer(golden("strava-connect"))
        assertEquals(
            Outcome.Ok("https://www.strava.com/oauth/authorize?client_id=123&state=abc"),
            strava.authorizeUrl(),
        )
        assertEquals("POST /api/v1/fitness/strava/connect", sent())
        answer("""{"authorizeUrl":"intent://evil"}""")
        assertEquals(Outcome.Err(AppError.InvalidResponse), strava.authorizeUrl())
    }

    @Test
    fun `a sync takes a 202 and disconnecting a 204`() = runTest {
        empty(202)
        assertEquals(Outcome.Ok(Unit), strava.sync())
        assertEquals("POST /api/v1/fitness/strava/sync", sent())
        empty(204)
        assertEquals(Outcome.Ok(Unit), strava.disconnect())
        assertEquals("DELETE /api/v1/fitness/strava", sent())
    }
}
