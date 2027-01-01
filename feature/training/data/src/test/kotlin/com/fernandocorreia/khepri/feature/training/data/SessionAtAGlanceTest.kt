package com.fernandocorreia.khepri.feature.training.data

import com.fernandocorreia.khepri.core.api.endpoint.ActivityApi
import com.fernandocorreia.khepri.core.api.endpoint.LiftsApi
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.common.GlanceSession
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import com.fernandocorreia.khepri.feature.training.data.repository.SessionAtAGlanceImpl
import com.fernandocorreia.khepri.feature.training.domain.model.Plan
import com.fernandocorreia.khepri.feature.training.domain.model.PlanDay
import com.fernandocorreia.khepri.feature.training.domain.model.PlanEdit
import com.fernandocorreia.khepri.feature.training.domain.model.Training
import com.fernandocorreia.khepri.feature.training.domain.repository.TrainingRepository
import java.time.Clock
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.OkHttpClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** Wednesday 23 September in New York, and already Thursday in UTC. */
class SessionAtAGlanceTest {
    private val clock = Clock.fixed(Instant.parse("2026-09-24T02:00:00Z"), ZoneId.of("America/New_York"))
    private val server = MockWebServer()
    private val answers = mutableMapOf<String, String>()
    private val training = PlannedDays()
    private lateinit var glance: SessionAtAGlanceImpl

    @BeforeEach
    fun start() {
        server.dispatcher =
            object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val body = answers[request.url.encodedPath.removePrefix("/api/v1/")]
                    return MockResponse.Builder()
                        .code(if (body == null) 404 else 200)
                        .addHeader("Content-Type", "application/json")
                        .body(body ?: "{}")
                        .build()
                }
            }
        server.start()
        val retrofit = khepriRetrofit(server.url("/").toString(), OkHttpClient())
        glance =
            SessionAtAGlanceImpl(
                training,
                retrofit.create(ActivityApi::class.java),
                retrofit.create(LiftsApi::class.java),
                clock,
            )
    }

    @AfterEach fun stop() = server.close()

    private fun day(weekday: String, done: Boolean = false, next: Boolean = false, at: LocalTime? = null) =
        PlanDay(weekday, "$weekday's session", emptyList(), done, next, at)

    private fun session(id: String, ended: String, status: String = "completed") =
        """{"id":"$id","activityCode":"strength_training","activityName":"Strength","source":"manual",""" +
            """"status":"$status","startedAt":"2026-09-23T12:00:00Z","totalPausedSeconds":0,""" +
            """"elapsedSeconds":60,"endedAt":"$ended"}"""

    private fun sessions(vararg all: String) {
        val golden = requireNotNull(javaClass.getResource("/activity-overview.golden.json")).readText()
        val kinds = golden.substringAfter("\"kinds\"", "").substringBeforeLast("}")
        answers["activity"] = """{"recent":[${all.joinToString(",")}],"kinds"$kinds}"""
    }

    private fun recap(id: String, weekday: String, seconds: Int) {
        val golden = requireNotNull(javaClass.getResource("/lift_recap.golden.json")).readText()
        answers["lifts/sessions/$id/recap"] =
            golden
                .replace(Regex(""""planWeekday": ?"[^"]*""""), """"planWeekday":"$weekday"""")
                .replace(Regex(""""durationSeconds": ?\d+"""), """"durationSeconds":$seconds""")
    }

    private suspend fun read() = (glance.read() as Outcome.Ok).value

    @Test
    fun `the next session comes with its day and time, and is today's by the account's day`() = runTest {
        training.days = listOf(day("Monday"), day("Wednesday", next = true, at = LocalTime.of(7, 30)))
        assertEquals(
            GlanceSession.Planned("Wednesday's session", DayOfWeek.WEDNESDAY, LocalTime.of(7, 30), isToday = true),
            read(),
        )
        training.days = listOf(day("Thursday", next = true))
        assertEquals(GlanceSession.Planned("Thursday's session", DayOfWeek.THURSDAY, null, isToday = false), read())
    }

    @Test
    fun `today's finished session comes before the next, with its length`() = runTest {
        training.days = listOf(day("Wednesday", done = true), day("Friday", next = true))
        sessions(
            session("run", "2026-09-24T01:00:00Z"),
            session("lift", "2026-09-23T13:00:00Z"),
            session("early", "2026-09-23T03:00:00Z"),
        )
        recap("run", "", 1800)
        recap("lift", "wednesday", 3120)
        recap("early", "Wednesday", 60)
        assertEquals(GlanceSession.Done("Wednesday's session", Duration.ofMinutes(52)), read())
    }

    @Test
    fun `a length nobody can say is left out`() = runTest {
        training.days = listOf(day("Wednesday", done = true))
        assertEquals(GlanceSession.Done("Wednesday's session", null), read())
        sessions(session("early", "2026-09-23T03:00:00Z"), session("off", "2026-09-23T13:00:00Z", "cancelled"))
        recap("early", "Wednesday", 60)
        recap("off", "Wednesday", 60)
        assertEquals(GlanceSession.Done("Wednesday's session", null), read())
    }

    @Test
    fun `no plan is no session, and no answer is not`() = runTest {
        training.days = null
        assertEquals(null, read())
        training.answer = Outcome.Err(AppError.Network(interrupted = false))
        assertEquals(training.answer, glance.read())
    }

    private class PlannedDays : TrainingRepository {
        var days: List<PlanDay>? = null
        var answer: Outcome<Unit> = Outcome.Ok(Unit)

        override fun observe(): Flow<Cached<Training>?> {
            val plan = days?.let { Plan("p", "Plan", "", 4, it, emptyList()) }
            return flowOf(Cached(Training(plan), Instant.EPOCH))
        }

        override suspend fun refresh() = answer

        override suspend fun loadPlan(planId: String) = error("not asked")

        override suspend fun follow(planId: String) = error("not asked")

        override suspend fun edit(version: String, change: PlanEdit) = error("not asked")
    }
}
