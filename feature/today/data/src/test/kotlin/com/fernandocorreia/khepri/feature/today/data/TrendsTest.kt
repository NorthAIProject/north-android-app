package com.fernandocorreia.khepri.feature.today.data

import androidx.room3.Room
import androidx.room3.useReaderConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.api.ApiJson
import com.fernandocorreia.khepri.core.api.endpoint.DayApi
import com.fernandocorreia.khepri.core.api.endpoint.FastingApi
import com.fernandocorreia.khepri.core.api.endpoint.TodayApi
import com.fernandocorreia.khepri.core.api.model.TodayResponseDto
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.database.KhepriDatabase
import com.fernandocorreia.khepri.core.database.snapshot.AccountSnapshots
import com.fernandocorreia.khepri.core.database.snapshot.SnapshotCache
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import com.fernandocorreia.khepri.feature.today.data.repository.TodayRepositoryImpl
import com.fernandocorreia.khepri.feature.today.domain.model.DayTrend
import com.fernandocorreia.khepri.feature.today.domain.model.DayTrends
import com.fernandocorreia.khepri.feature.today.domain.model.FastBar
import com.fernandocorreia.khepri.feature.today.domain.model.TrendKey
import com.fernandocorreia.khepri.feature.today.domain.model.TrendSample
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import javax.inject.Provider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TrendsTest {
    private val server = MockWebServer()
    private val signedIn =
        object : SignedInState {
            override val account = MutableStateFlow<String?>("a")
        }
    private val database =
        Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), KhepriDatabase::class.java)
            .setDriver(AndroidSQLiteDriver())
            .build()
    private val clock = Clock.fixed(Instant.parse("2026-11-26T09:00:00Z"), ZoneOffset.UTC)
    private val dispatchers =
        object : DispatcherProvider {
            override val main = Dispatchers.Default
            override val io = Dispatchers.Default
            override val default = Dispatchers.Default
        }
    private val cache = SnapshotCache(database, ApiJson.default, clock, dispatchers)
    private val accountScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val snapshots by lazy { AccountSnapshots(cache, Provider { signedIn }, accountScope, clock) }
    private lateinit var repository: TodayRepositoryImpl

    @Before
    fun start() {
        server.start()
        val client = OkHttpClient.Builder().retryOnConnectionFailure(false).build()
        val retrofit = khepriRetrofit(server.url("/").toString(), client)
        repository =
            TodayRepositoryImpl(
                retrofit.create(TodayApi::class.java),
                retrofit.create(DayApi::class.java),
                retrofit.create(FastingApi::class.java),
                snapshots,
                clock,
            )
    }

    @After
    fun stop() {
        accountScope.cancel()
        server.close()
        database.close()
    }

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(
            MockResponse.Builder().code(code).addHeader("Content-Type", "application/json").body(body).build()
        )

    private suspend fun seed() = cache.putIf({ true }, "a", "today", Goldens.today(), TodayResponseDto.serializer())

    private suspend fun table(): List<String> = database.useReaderConnection { connection ->
        connection.usePrepared("SELECT accountId, `key`, json FROM snapshots ORDER BY accountId, `key`") { row ->
            buildList { while (row.step()) add("${row.getText(0)}|${row.getText(1)}|${row.getText(2)}") }
        }
    }

    @Test
    fun `the golden trends map every field, and nothing is stored`() = runTest {
        seed()
        val before = table()
        answer(Goldens.text("day_trends"))

        val result = repository.trends()

        val systolic =
            DayTrend(
                TrendKey.Systolic,
                "mmHg",
                listOf(
                    TrendSample(Instant.parse("2026-09-20T08:00:00Z"), 118.0),
                    TrendSample(Instant.parse("2026-09-26T08:00:00Z"), 122.0),
                ),
                headline = 122.0,
                count = 2,
                windowDays = 90,
            )
        val fast = FastBar(Instant.parse("2026-09-25T08:00:00Z"), 16.4, 16, met = true)
        assertEquals(Outcome.Ok(DayTrends(listOf(systolic), listOf(fast))), result)
        assertEquals("/api/v1/day/trends", requireNotNull(server.takeRequest().url).encodedPath)
        assertEquals(before, table())
    }

    @Test
    fun `a series under a key this build does not know is left out`() = runTest {
        val golden = Goldens.json("day_trends")
        val known = golden.getValue("series").jsonArray.single().jsonObject
        val unknown = known.with("key", JsonPrimitive("resting_heart_rate"))
        answer(golden.with("series", JsonArray(listOf(unknown, known))).toString())

        val result = repository.trends()

        assertEquals(listOf(TrendKey.Systolic), (result as Outcome.Ok).value.series.map { it.key })
    }

    @Test
    fun `a failure is an error and leaves the snapshot table unchanged`() = runTest {
        seed()
        val before = table()
        answer("""{"error":{"message":"down"}}""", code = 500)
        answer("""{"error":{"message":"down"}}""", code = 500)

        val result = repository.trends()

        assertTrue(result is Outcome.Err)
        assertTrue((result as Outcome.Err).error !is AppError.SignedOut)
        assertEquals(before, table())
        assertEquals(1, before.size)
    }
}
