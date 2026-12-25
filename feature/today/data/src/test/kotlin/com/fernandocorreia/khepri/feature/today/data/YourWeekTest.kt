package com.fernandocorreia.khepri.feature.today.data

import com.fernandocorreia.khepri.core.api.endpoint.RecapApi
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import com.fernandocorreia.khepri.feature.today.data.repository.YourWeekRepositoryImpl
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class YourWeekTest {
    private val server = MockWebServer()

    @BeforeEach fun start() = server.start()

    @AfterEach fun stop() = server.close()

    @Test
    fun `the week is the seven day recap`() = runTest {
        server.enqueue(MockResponse(body = Goldens.text("recap"), headers = JSON))
        val retrofit = khepriRetrofit(server.url("/").toString(), OkHttpClient())
        val week = (YourWeekRepositoryImpl(retrofit.create(RecapApi::class.java)).week() as Outcome.Ok).value
        assertEquals("/api/v1/recap?range=week", server.takeRequest().target)
        assertEquals(listOf(3, 1, 1), listOf(week.activeDays, week.workouts, week.checkIns))
        assertEquals(7, week.days.size)
        // Sets without a finished workout are training too.
        assertEquals(listOf(false, true), week.days.take(2).map { it.trained })
    }

    private companion object {
        val JSON = okhttp3.Headers.headersOf("Content-Type", "application/json")
    }
}
