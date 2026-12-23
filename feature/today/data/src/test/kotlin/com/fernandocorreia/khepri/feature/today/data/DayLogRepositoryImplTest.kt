package com.fernandocorreia.khepri.feature.today.data

import com.fernandocorreia.khepri.core.api.endpoint.CaffeineApi
import com.fernandocorreia.khepri.core.api.endpoint.CareApi
import com.fernandocorreia.khepri.core.api.endpoint.ScreenTimeApi
import com.fernandocorreia.khepri.core.api.endpoint.SupplementsApi
import com.fernandocorreia.khepri.core.api.endpoint.TrackersApi
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import com.fernandocorreia.khepri.feature.today.data.repository.DayLogRepositoryImpl
import com.fernandocorreia.khepri.feature.today.domain.model.DayEntry
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DayLogRepositoryImplTest {
    private val server = MockWebServer().also { it.start() }
    private val retrofit = khepriRetrofit(server.url("/").toString(), OkHttpClient())
    private val repository =
        DayLogRepositoryImpl(
            retrofit.create(CareApi::class.java),
            retrofit.create(CaffeineApi::class.java),
            retrofit.create(SupplementsApi::class.java),
            retrofit.create(ScreenTimeApi::class.java),
            retrofit.create(TrackersApi::class.java),
        )

    @AfterEach fun stop() = server.close()

    private fun golden(name: String) =
        requireNotNull(javaClass.getResource("/$name.golden.json")) { "no golden $name" }.readText()

    private fun answer(body: String, code: Int) =
        server.enqueue(
            MockResponse.Builder().code(code).addHeader("Content-Type", "application/json").body(body).build()
        )

    /** Logs [entry], which is answered as the contract says, and returns the request it made. */
    private fun sent(entry: DayEntry, golden: String, code: Int = 201): String = runBlocking {
        answer(golden(golden), code)
        assertEquals(Outcome.Ok(Unit), repository.log(entry))
        val request = server.takeRequest()
        "${request.method} ${request.target.removePrefix("/api/v1/")} ${request.body?.utf8().orEmpty()}".trim()
    }

    @Test
    fun `each entry sends what iOS sends`() {
        assertEquals("""POST care/water {"amountMl":330}""", sent(DayEntry.Water(330), "care"))
        assertEquals("""POST caffeine {"preset":"espresso"}""", sent(DayEntry.Caffeine("espresso"), "caffeine"))
        assertEquals(
            """POST caffeine {"mg":180,"label":"Cold brew"}""",
            sent(DayEntry.CaffeineAmount(180, "Cold brew"), "caffeine"),
        )
        assertEquals("""POST caffeine {"mg":180}""", sent(DayEntry.CaffeineAmount(180, null), "caffeine"))
        assertEquals(
            """POST supplements {"preset":"creatine","count":2}""",
            sent(DayEntry.Supplement("creatine", 2), "supplements"),
        )
        assertEquals(
            """PUT screen-time {"minutes":150,"source":"manual"}""",
            sent(DayEntry.ScreenTime(150), "screen_time", code = 200),
        )
        assertEquals(
            """POST trackers {"name":"Dentist","lastDoneOn":"2026-05-02"}""",
            sent(DayEntry.NewTracker("Dentist", LocalDate.of(2026, 5, 2)), "trackers"),
        )
        assertEquals("POST trackers/t1/done", sent(DayEntry.TrackerDone("t1"), "trackers", code = 200))
    }

    @Test
    fun `a refusal is told, and nothing is sent twice`() = runBlocking {
        answer("""{"error":{"code":"not_found","message":"Gone."}}""", 404)
        val outcome = repository.log(DayEntry.TrackerDone("t1"))
        assertTrue((outcome as Outcome.Err).error is AppError.NotFound)
        assertEquals(1, server.requestCount)
    }
}
