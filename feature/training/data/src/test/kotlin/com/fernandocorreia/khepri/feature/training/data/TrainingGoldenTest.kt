package com.fernandocorreia.khepri.feature.training.data

import com.fernandocorreia.khepri.core.api.endpoint.TrainingApi
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import com.fernandocorreia.khepri.feature.training.data.local.StoredTraining
import com.fernandocorreia.khepri.feature.training.data.repository.TrainingRemote
import com.fernandocorreia.khepri.feature.training.domain.model.PlanDay
import com.fernandocorreia.khepri.feature.training.domain.model.PlanExercise
import com.fernandocorreia.khepri.feature.training.domain.model.PlanSummary
import com.fernandocorreia.khepri.feature.training.domain.model.PlanSummaryDay
import com.fernandocorreia.khepri.feature.training.domain.model.WeekSession
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.test.runTest
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.Headers
import okhttp3.OkHttpClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** The server's own examples, through the real client: a field that moved in the contract fails here. */
class TrainingGoldenTest {
    private val server = MockWebServer()

    @BeforeEach
    fun start() {
        server.dispatcher =
            object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val path = request.url.encodedPath
                    val golden =
                        when {
                            path.endsWith("/training/plans") -> "plans"
                            path.endsWith("/training/week") -> "week"
                            else -> "plan"
                        }
                    val body = checkNotNull(javaClass.getResource("/$golden.golden.json")).readText()
                    return MockResponse(200, Headers.headersOf("Content-Type", "application/json"), body)
                }
            }
        server.start()
    }

    @AfterEach fun stop() = server.close()

    @Test
    fun `the plan, the list and the week are read whole`() = runTest {
        val api = khepriRetrofit(server.url("/").toString(), OkHttpClient()).create(TrainingApi::class.java)
        val remote = TrainingRemote(api, Clock.systemUTC())
        val stored = (remote.everything(null) as Outcome.Ok).value
        val training = stored.toTraining()
        val plan = checkNotNull(training.plan)
        assertEquals(PLAN, plan.id)
        assertEquals("Strength base", plan.name)
        assertEquals("Three full-body days to build the habit first.", plan.rationale)
        assertEquals(8, plan.weeksTotal)
        assertEquals(listOf("Thursday has no exercises."), plan.problems)
        val squat =
            PlanExercise(
                name = "Goblet squat",
                sets = 3,
                reps = "8-12",
                restSeconds = 90,
                formCues = "Knees track over toes.",
                catalogSlug = "goblet-squat",
                hasArt = true,
            )
        val seven = LocalTime.of(7, 0)
        assertEquals(
            listOf(
                PlanDay("Monday", "Lower body", listOf(squat), completedThisWeek = true, startTime = seven),
                PlanDay("Thursday", "Upper body", emptyList(), isNext = true),
            ),
            plan.days,
        )
        val monday =
            WeekSession(
                weekday = "Monday",
                date = LocalDate.of(2026, 9, 28),
                planId = PLAN,
                planName = "Strength base",
                dayIndex = 0,
                focus = "Lower body",
                exerciseCount = 1,
                completed = true,
                startTime = seven,
            )
        val thursday =
            WeekSession(
                weekday = "Thursday",
                date = LocalDate.of(2026, 10, 1),
                planId = PLAN,
                planName = "Strength base",
                dayIndex = 1,
                focus = "Upper body",
                exerciseCount = 0,
                isNext = true,
            )
        assertEquals(listOf(monday, thursday), training.week?.sessions)
        assertEquals(thursday, training.week?.next)
        assertEquals(false, training.week?.custom)
        val summary =
            PlanSummary(PLAN, "Strength base", listOf(day("Monday", "Lower body"), day("Thursday", "Upper body")))
        assertEquals(listOf(summary), StoredTraining(others = plans(api)).toTraining().otherPlans)
    }

    private suspend fun plans(api: TrainingApi) = checkNotNull(api.listPlans().body()).plans

    private fun day(weekday: String, focus: String) = PlanSummaryDay(weekday, focus)

    private companion object {
        const val PLAN = "abababab-abab-abab-abab-abababababab"
    }
}
