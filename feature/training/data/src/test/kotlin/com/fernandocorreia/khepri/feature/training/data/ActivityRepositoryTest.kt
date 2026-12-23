package com.fernandocorreia.khepri.feature.training.data

import com.fernandocorreia.khepri.core.api.endpoint.ActivityApi
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import com.fernandocorreia.khepri.feature.training.data.repository.ActivityRepositoryImpl
import com.fernandocorreia.khepri.feature.training.domain.model.ActivityLog
import java.time.Instant
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Headers
import okhttp3.OkHttpClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class ActivityRepositoryTest {
    private val server = MockWebServer()
    private lateinit var repository: ActivityRepositoryImpl
    private val session = ActivityLog(ActivityLog.STRENGTH, Instant.parse("2026-12-21T18:00:00Z"), minutes = 45)

    @BeforeEach
    fun start() {
        server.start()
        val retrofit = khepriRetrofit(server.url("/").toString(), OkHttpClient())
        repository = ActivityRepositoryImpl(retrofit.create(ActivityApi::class.java))
    }

    @AfterEach fun stop() = server.close()

    @Test
    fun `a finished session is sent with its start, and no distance`() = runTest {
        answer(201, SESSION)
        assertEquals(Outcome.Ok(Unit), repository.log(session))
        val request = server.takeRequest()
        assertEquals("/api/v1/activity/log", request.url.encodedPath)
        assertEquals(
            """{"activityCode":"strength_training","durationMinutes":45,"startedAt":"2026-12-21T18:00:00.000Z"}""",
            request.body?.utf8(),
        )
    }

    @Test
    fun `a refusal is passed on`() = runTest {
        answer(500, "{}")
        val answer = repository.log(session)
        assertTrue((answer as Outcome.Err).error is AppError.Server)
    }

    private fun answer(code: Int, body: String) =
        server.enqueue(MockResponse(code, Headers.headersOf("Content-Type", "application/json"), body))

    private companion object {
        const val SESSION =
            """{"id":"a1","activityCode":"strength_training","activityName":"Strength","source":"manual","""" +
                """status":"completed","startedAt":"2026-12-21T18:00:00Z","totalPausedSeconds":0,"elapsedSeconds":2700}"""
    }
}
