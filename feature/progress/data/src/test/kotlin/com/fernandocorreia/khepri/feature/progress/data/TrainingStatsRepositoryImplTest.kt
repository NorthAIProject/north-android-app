package com.fernandocorreia.khepri.feature.progress.data

import com.fernandocorreia.khepri.core.api.endpoint.TrainingStatsApi
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import com.fernandocorreia.khepri.feature.progress.data.repository.TrainingStatsRepositoryImpl
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsRange
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsState
import java.time.YearMonth
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.OkHttpClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class TrainingStatsRepositoryImplTest {
    private val server = MockWebServer()
    private lateinit var repository: TrainingStatsRepositoryImpl

    @BeforeEach
    fun start() {
        server.start()
        val client = OkHttpClient.Builder().retryOnConnectionFailure(false).build()
        val retrofit = khepriRetrofit(server.url("/").toString(), client)
        repository = TrainingStatsRepositoryImpl(retrofit.create(TrainingStatsApi::class.java))
    }

    @AfterEach fun stop() = server.close()

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(
            MockResponse.Builder().code(code).addHeader("Content-Type", "application/json").body(body).build()
        )

    private fun sent(): RecordedRequest = requireNotNull(server.takeRequest(1, TimeUnit.SECONDS))

    private fun RecordedRequest.pathAndQuery() = url.encodedPath to url.encodedQuery

    private fun <T> Outcome<T>.value(): T = (this as Outcome.Ok).value

    @Test
    fun `strength asks for its window and maps the golden`() = runTest {
        answer(Goldens.text("strength"))
        answer(Goldens.text("strength_needs_data"))

        val quarter = repository.strength(StatsRange.Quarter).value()
        val year = repository.strength(StatsRange.Year).value()

        assertEquals(3, quarter.lifts.size)
        assertEquals(StatsState.NeedsData, year.lifts.single().state)
        assertEquals(
            "GET",
            sent()
                .also { assertEquals("/api/v1/training-stats/strength" to "range=quarter", it.pathAndQuery()) }
                .method,
        )
        assertEquals("/api/v1/training-stats/strength" to "range=year", sent().pathAndQuery())
    }

    @Test
    fun `every window goes out by its wire name`() = runTest {
        StatsRange.entries.forEach {
            answer(Goldens.text("body"))
            repository.body(it)
        }
        assertEquals(
            listOf("range=week", "range=month", "range=quarter", "range=year"),
            StatsRange.entries.map { sent().url.encodedQuery },
        )
    }

    @Test
    fun `rep records are asked for by the lift's key, encoded`() = runTest {
        answer(Goldens.text("rep_records"))
        answer(Goldens.text("rep_records"))

        val records = repository.repRecords("barbell-squat").value()
        repository.repRecords("goblet squat")

        assertEquals(listOf(1, 5, 8), records.rows.map { it.reps })
        assertEquals("/api/v1/training-stats/strength/barbell-squat/rep-records" to null, sent().pathAndQuery())
        assertEquals("/api/v1/training-stats/strength/goblet%20squat/rep-records", sent().url.encodedPath)
    }

    @Test
    fun `body, balance and plan map their goldens from their own paths`() = runTest {
        answer(Goldens.text("body"))
        answer(Goldens.text("balance"))
        answer(Goldens.text("plan"))

        assertEquals(-0.31, repository.body(StatsRange.Month).value().weight.ratePerWeekKg)
        assertEquals(4, repository.balance().value().weeks.size)
        assertEquals(5, repository.plan().value().weeksOnTarget)

        assertEquals("/api/v1/training-stats/body" to "range=month", sent().pathAndQuery())
        assertEquals("/api/v1/training-stats/balance" to "weeks=8", sent().pathAndQuery())
        assertEquals("/api/v1/training-stats/plan" to "weeks=12", sent().pathAndQuery())
    }

    @Test
    fun `no plan is an answer, not an error`() = runTest {
        answer(Goldens.text("plan_no_plan"))

        val plan = repository.plan().value()

        assertFalse(plan.hasPlan)
        assertEquals(StatsState.NeedsData, plan.state)
    }

    @Test
    fun `changes leave the month to the server unless one is asked for`() = runTest {
        answer(Goldens.text("changes"))
        answer(Goldens.text("changes_needs_data"))

        assertEquals(YearMonth.of(2026, 11), repository.changes(null).value().month)
        assertEquals(StatsState.NeedsData, repository.changes(YearMonth.of(2026, 3)).value().state)

        assertEquals("/api/v1/training-stats/changes" to null, sent().pathAndQuery())
        assertEquals("/api/v1/training-stats/changes" to "month=2026-03", sent().pathAndQuery())
    }

    @Test
    fun `a missing route or lift is an ordinary error, asked once`() = runTest {
        answer("""{"error":{"message":"Not found"}}""", code = 404)
        answer("""{"error":{"message":"Not found"}}""", code = 404)

        assertEquals(Outcome.Err(AppError.NotFound("Not found")), repository.repRecords("no-such-lift"))
        assertEquals(Outcome.Err(AppError.NotFound("Not found")), repository.balance())
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `a month that has not started is refused with its field`() = runTest {
        answer("""{"error":{"message":"Check the request","fields":{"month":"has not started"}}}""", code = 422)

        assertEquals(
            Outcome.Err(AppError.FieldValidation("Check the request", mapOf("month" to "has not started"))),
            repository.changes(YearMonth.of(2027, 6)),
        )
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `a server failure is an error after the one retry a read gets`() = runTest {
        answer("""{"error":{"message":"down"}}""", code = 500)
        answer("""{"error":{"message":"down"}}""", code = 500)

        val result = repository.plan()

        assertTrue(result is Outcome.Err && result.error !is AppError.SignedOut)
    }

    @Test
    fun `one block failing does not touch the next`() = runTest {
        answer("""{"error":{"message":"Not found"}}""", code = 404)
        answer(Goldens.text("balance"))

        assertTrue(repository.plan() is Outcome.Err)
        assertTrue(repository.balance() is Outcome.Ok)
    }

    @Test
    fun `a body this build cannot read or map is an invalid response`() = runTest {
        answer("""{"month":"2026-11"}""")
        answer(Goldens.json("changes").with("month", JsonPrimitive("soon")).toString())

        assertEquals(Outcome.Err(AppError.InvalidResponse), repository.changes(null))
        assertEquals(Outcome.Err(AppError.InvalidResponse), repository.changes(null))
    }
}
