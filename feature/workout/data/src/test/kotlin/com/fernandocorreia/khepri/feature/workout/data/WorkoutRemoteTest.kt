package com.fernandocorreia.khepri.feature.workout.data

import com.fernandocorreia.khepri.core.api.endpoint.ActivityApi
import com.fernandocorreia.khepri.core.api.endpoint.HorizonApi
import com.fernandocorreia.khepri.core.api.endpoint.LiftsApi
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import com.fernandocorreia.khepri.feature.workout.data.remote.RemoteLiftSets
import com.fernandocorreia.khepri.feature.workout.data.remote.RemoteWorkoutRecaps
import com.fernandocorreia.khepri.feature.workout.data.remote.RemoteWorkoutTimer
import com.fernandocorreia.khepri.feature.workout.data.remote.toBestSet
import com.fernandocorreia.khepri.feature.workout.domain.model.BestSet
import com.fernandocorreia.khepri.feature.workout.domain.model.LoggedSet
import com.fernandocorreia.khepri.feature.workout.domain.model.NextSet
import com.fernandocorreia.khepri.feature.workout.domain.model.RecapExercise
import com.fernandocorreia.khepri.feature.workout.domain.model.RecordedSession
import com.fernandocorreia.khepri.feature.workout.domain.model.SetKind
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Headers
import okhttp3.OkHttpClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class WorkoutRemoteTest {
    private val server = MockWebServer()
    private val retrofit by lazy {
        khepriRetrofit(server.url("/").toString(), OkHttpClient.Builder().retryOnConnectionFailure(false).build())
    }
    private val timer by lazy { RemoteWorkoutTimer(retrofit.create(ActivityApi::class.java)) }
    private val lifts by lazy {
        RemoteLiftSets(retrofit.create(LiftsApi::class.java), retrofit.create(HorizonApi::class.java))
    }
    private val squat =
        LoggedSet(
            id = "6f1c9a52-0d3b-4b8e-9c55-0a4d2f7e1b10",
            exerciseKey = "goblet-squat",
            exerciseName = "Goblet squat",
            exerciseSlug = "goblet-squat",
            setNumber = 2,
            weightKg = 22.5,
            reps = 8,
            kind = SetKind.Work,
            rir = null,
            performedAt = Instant.parse("2026-12-23T18:05:00Z"),
        )

    @BeforeEach fun start() = server.start()

    @AfterEach fun stop() = server.close()

    @Test
    fun `the timer starts for the plan's day, and each step names the session`() = runTest {
        listOf("active", "paused", "active", "completed").forEach { answer(200, session(it)) }
        answer(204, "")
        val statuses =
            listOf(timer.start("Wednesday"), timer.pause("s1"), timer.resume("s1"), timer.stop("s1")).map {
                (it as Outcome.Ok).value.status
            }
        assertEquals(Outcome.Ok(Unit), timer.cancel("s1"))
        val open = RecordedSession.Status.Active
        assertEquals(
            listOf(open, RecordedSession.Status.Paused, open, RecordedSession.Status.Completed),
            statuses,
        )
        val start = server.takeRequest()
        assertEquals("""{"activityCode":"strength_training","planWeekday":"Wednesday"}""", start.body?.utf8())
        val paths = List(4) { server.takeRequest().let { "${it.method} ${it.url.encodedPath}" } }
        val base = "/api/v1/activity/s1"
        assertEquals(listOf("POST $base/pause", "POST $base/resume", "POST $base/stop", "DELETE $base"), paths)
    }

    @Test
    fun `a workout already over is recorded with its own start and length`() = runTest {
        answer(201, session("completed"))
        timer.log(Instant.parse("2026-12-23T18:05:00Z"), Duration.ofSeconds(2_459))
        assertEquals(
            """{"activityCode":"strength_training","durationMinutes":40,"startedAt":"2026-12-23T18:05:00.000Z"}""",
            server.takeRequest().body?.utf8(),
        )
    }

    @Test
    fun `the open session is the one the overview has`() = runTest {
        answer(200, golden("activity-overview"))
        val open = (timer.open() as Outcome.Ok).value
        assertTrue(open == null || open.isOpen)
        answer(200, """{"todayCalories":0,"recent":[],"kinds":[]}""")
        assertNull((timer.open() as Outcome.Ok).value)
    }

    @Test
    fun `a work set leaves out what it does not need`() = runTest {
        answer(201, SAVED)
        assertEquals(Outcome.Ok("set-9"), lifts.log(squat, "s1"))
        assertEquals(
            """{"exerciseName":"Goblet squat","setNumber":2,"weightKg":22.5,"reps":8,"exerciseSlug":"goblet-squat",""" +
                """"performedAt":"2026-12-23T18:05:00.000Z","activitySessionId":"s1",""" +
                """"clientId":"6f1c9a52-0d3b-4b8e-9c55-0a4d2f7e1b10"}""",
            server.takeRequest().body?.utf8(),
        )
    }

    @Test
    fun `a warm-up and a drop set say so, with their reserve`() = runTest {
        answer(201, SAVED)
        answer(201, SAVED)
        lifts.log(squat.copy(kind = SetKind.WarmUp, exerciseSlug = null), null)
        lifts.log(squat.copy(kind = SetKind.Drop, rir = 0), null)
        val warmUp = server.takeRequest().body?.utf8().orEmpty()
        assertTrue(""""kind":"warmup"""" in warmUp && "exerciseSlug" !in warmUp && "activitySessionId" !in warmUp)
        val drop = server.takeRequest().body?.utf8().orEmpty()
        assertTrue(""""kind":"drop","rir":0""" in drop)
    }

    @Test
    fun `a refused set says why`() = runTest {
        answer(422, """{"error":{"message":"Reps must be positive.","fields":{"reps":"min"}}}""")
        val error = (lifts.log(squat, null) as Outcome.Err).error
        assertEquals("Reps must be positive.", (error as AppError.FieldValidation).message)
    }

    @Test
    fun `last time comes by exercise, thirty at most`() = runTest {
        answer(200, golden("lift_last"))
        val last = (lifts.last(List(31) { "lift $it" }) as Outcome.Ok).value
        assertTrue(last.isNotEmpty() && last.values.all { sets -> sets.isNotEmpty() })
        assertEquals(30, server.takeRequest().url.queryParameterValues("exercise").size)
    }

    @Test
    fun `suggestions come by exercise, and a name with a comma is not asked for`() = runTest {
        answer(200, NEXT)
        val next = lifts.next(listOf("goblet-squat", "press, seated"))
        assertEquals(Outcome.Ok(mapOf("goblet-squat" to NextSet(22.5, 6, "Mais peso, menos repetições"))), next)
        assertEquals("goblet-squat", server.takeRequest().url.queryParameter("keys"))
        assertEquals(Outcome.Ok(emptyMap<String, NextSet>()), lifts.next(listOf("press, seated")))
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `the recap has numbers to write in any units`() = runTest {
        answer(200, golden("lift_recap"))
        val recap = (RemoteWorkoutRecaps(retrofit.create(LiftsApi::class.java)).recap("s1") as Outcome.Ok).value
        assertEquals("/api/v1/lifts/sessions/s1/recap", server.takeRequest().url.encodedPath)
        assertTrue(recap.sentence.orEmpty().startsWith("42 minutes"))
        assertEquals(
            listOf(RecapExercise("Barbell squat", 2, 1025.0, BestSet(105.0, 5), 122.5, 5.8, 975.0)),
            recap.exercises,
        )
        assertEquals(BestSet(22.5, 8), "22.5 kg × 8".toBestSet())
        listOf("", "12 reps", "kg × 5", "105 kg × 0").forEach { assertNull(it.toBestSet()) }
    }

    private fun session(status: String) =
        """{"id":"s1","activityCode":"strength_training","activityName":"Strength","source":"manual","status":""" +
            """"$status","startedAt":"2026-12-23T18:00:00Z","totalPausedSeconds":0,"elapsedSeconds":60}"""

    private fun golden(name: String) =
        requireNotNull(javaClass.getResourceAsStream("/$name.golden.json")).bufferedReader().readText()

    private fun answer(code: Int, body: String) =
        server.enqueue(MockResponse(code, Headers.headersOf("Content-Type", "application/json"), body))

    private companion object {
        const val SAVED =
            """{"id":"set-9","exerciseKey":"goblet-squat","exerciseName":"Goblet squat",""" +
                """"exerciseSlug":"goblet-squat","setNumber":2,"weightKg":22.5,"reps":8,"e1rmKg":28.5,"performedAt":"2026-12-23T18:05:00Z"}"""
        const val NEXT =
            """{"sets":[{"key":"goblet-squat","weightKg":22.5,"reps":6,"reason":"add_load","reasonText":""" +
                """"Mais peso, menos repetições","lastWeightKg":20,"lastReps":8}]}"""
    }
}
