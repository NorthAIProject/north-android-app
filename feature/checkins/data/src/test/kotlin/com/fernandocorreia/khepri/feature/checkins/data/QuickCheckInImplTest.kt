package com.fernandocorreia.khepri.feature.checkins.data

import com.fernandocorreia.khepri.core.api.endpoint.CheckInsApi
import com.fernandocorreia.khepri.core.common.QuickCheckInEnd
import com.fernandocorreia.khepri.core.common.QuickCheckInSource
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.checkins.data.repository.QuickCheckInImpl
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** iOS `QuickCheckInFilerTests`. */
class QuickCheckInImplTest {
    private val server = MockWebServer()
    private val bus = FakeDataChangeBus()
    private lateinit var filer: QuickCheckInImpl

    @BeforeEach
    fun start() {
        server.start()
        val client = OkHttpClient.Builder().retryOnConnectionFailure(false).build()
        val api = khepriRetrofit(server.url("/").toString(), client).create(CheckInsApi::class.java)
        filer = QuickCheckInImpl(api, immediateAccountWrites(), bus)
    }

    @AfterEach fun stop() = server.close()

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(
            MockResponse.Builder().code(code).addHeader("Content-Type", "application/json").body(body).build()
        )

    private fun golden(name: String): JsonObject =
        Json.parseToJsonElement(requireNotNull(javaClass.getResource("/$name.golden.json")) { name }.readText())
            .jsonObject

    private fun checkIns(hasToday: Boolean): String {
        val all = golden("check-ins")
        assertTrue(all["today"] is JsonObject)
        return (if (hasToday) all else JsonObject(all + ("today" to JsonNull))).toString()
    }

    @Test
    fun `a mood and an energy are filed from where they were tapped, and nothing else is said`() = runTest {
        answer(checkIns(hasToday = false))
        answer(golden("check-in-saved").toString())
        val end = filer.file(4, 2, QuickCheckInSource.Widget)
        val streak = golden("check-in-saved").getValue("streak").toString().toInt()
        assertEquals(Outcome.Ok(QuickCheckInEnd(isNew = true, streak)), end)
        server.takeRequest()
        assertEquals("""{"mood":4,"energy":2,"source":"widget"}""", server.takeRequest().body?.utf8())
        assertEquals(listOf(DataScope.Day), bus.emitted)
    }

    @Test
    fun `a check-in that is there is not written over`() = runTest {
        answer(checkIns(hasToday = true))
        val end = filer.file(4, 2, QuickCheckInSource.Notification)
        assertEquals(false, (end as Outcome.Ok).value.isNew)
        assertEquals(1, server.requestCount)
        assertEquals(emptyList<DataScope>(), bus.emitted)
    }

    @Test
    fun `nothing is filed while it is not known whether there is one`() = runTest {
        answer("""{"error":"down"}""", code = 500)
        assertTrue(filer.file(4, 2, QuickCheckInSource.Widget) is Outcome.Err)
        assertEquals(1, server.requestCount)
    }
}
