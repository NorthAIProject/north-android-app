package com.fernandocorreia.khepri.feature.training.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.api.endpoint.ActivityApi
import com.fernandocorreia.khepri.core.api.endpoint.BodyApi
import com.fernandocorreia.khepri.core.api.endpoint.ExercisesApi
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import com.fernandocorreia.khepri.feature.training.data.repository.ActivityRepositoryImpl
import com.fernandocorreia.khepri.feature.training.data.repository.LibraryRepositoryImpl
import com.fernandocorreia.khepri.feature.training.data.repository.MuscleRepositoryImpl
import com.fernandocorreia.khepri.feature.training.domain.model.ActivityKind
import com.fernandocorreia.khepri.feature.training.domain.model.ActivityLog
import com.fernandocorreia.khepri.feature.training.domain.model.ActivitySession
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Headers
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ActivityRepositoryTest {
    private val server = MockWebServer()
    private val kept = TestSnapshots()
    private val retrofit by lazy { khepriRetrofit(server.url("/").toString(), OkHttpClient()) }
    private val session = ActivityLog(ActivityLog.STRENGTH, Instant.parse("2026-12-21T18:00:00Z"), minutes = 45)

    private fun activities() = ActivityRepositoryImpl(retrofit.create(ActivityApi::class.java), kept.snapshots())

    private fun muscles() = MuscleRepositoryImpl(retrofit.create(BodyApi::class.java), kept.snapshots())

    private fun library() = LibraryRepositoryImpl(retrofit.create(ExercisesApi::class.java), kept.snapshots())

    @Before fun start() = server.start()

    @After
    fun stop() {
        server.close()
        kept.close()
    }

    @Test
    fun `a finished session is sent with its start, and no distance`() = runTest {
        answer(201, SESSION)
        assertEquals(Outcome.Ok(Unit), activities().log(session))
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
        val answer = activities().log(session)
        assertTrue((answer as Outcome.Err).error is AppError.Server)
    }

    @Test
    fun `what was done is shown until the process ends, and never kept on disk`() = runTest {
        // A few seconds short of the half hour reads as 30 minutes.
        answer(
            200,
            golden("activity-overview").replace(Regex(""""elapsedSeconds": ?1800"""), """"elapsedSeconds": 1790"""),
        )
        val repository = activities()
        assertEquals(Outcome.Ok(Unit), repository.refresh())
        val history = requireNotNull(repository.observe().first()).value
        val run =
            ActivitySession(
                "dededede-dede-dede-dede-dededededede",
                "Running (9.8 km/h)",
                Instant.parse("2026-09-23T07:00:00Z"),
                minutes = 30,
                calories = 212.5,
            )
        assertEquals(listOf(run), history.recent)
        assertEquals(
            listOf(ActivityKind("strength_training", "Strength training (general)", "strength")),
            history.kinds,
        )
        assertNull(activities().observe().first())
    }

    @Test
    fun `the muscles of the last week come hottest first, and are never kept on disk`() = runTest {
        answer(200, golden("body_map"))
        val repository = muscles()
        assertEquals(Outcome.Ok(Unit), repository.refresh())
        assertEquals("7", server.takeRequest().url.queryParameter("days"))
        val heat = requireNotNull(repository.observe().first()).value
        assertEquals(7, heat.days)
        assertEquals(heat.muscles.sortedByDescending { it.intensity }, heat.muscles)
        assertEquals("glutes", heat.muscles.first().id)
        assertEquals(LocalDate.of(2026, 9, 24), heat.muscles.first().lastTrainedOn)
        assertNull(muscles().observe().first())
    }

    @Test
    fun `the library's first page is there for the next process`() = runTest {
        answer(200, golden("exercises"))
        assertEquals(Outcome.Ok(Unit), library().refresh())
        val url = server.takeRequest().url
        assertEquals("60", url.queryParameter("limit"))
        assertNull(url.queryParameter("q"))
        assertEquals(listOf("push-up"), library().observe().first()?.value?.map { it.slug })
    }

    private fun golden(name: String) =
        requireNotNull(javaClass.getResourceAsStream("/$name.golden.json")).bufferedReader().readText()

    private fun answer(code: Int, body: String) =
        server.enqueue(MockResponse(code, Headers.headersOf("Content-Type", "application/json"), body))

    private companion object {
        const val SESSION =
            """{"id":"a1","activityCode":"strength_training","activityName":"Strength","source":"manual","""" +
                """status":"completed","startedAt":"2026-12-21T18:00:00Z","totalPausedSeconds":0,"elapsedSeconds":2700}"""
    }
}
