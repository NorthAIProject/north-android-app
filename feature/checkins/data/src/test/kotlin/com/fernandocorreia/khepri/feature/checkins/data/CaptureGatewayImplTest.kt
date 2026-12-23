package com.fernandocorreia.khepri.feature.checkins.data

import com.fernandocorreia.khepri.core.api.endpoint.CaptureApi
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.CaptureOutcome
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.checkins.data.repository.CaptureGatewayImpl
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class CaptureGatewayImplTest {
    private val server = MockWebServer()
    private val bus = FakeDataChangeBus()
    private lateinit var gateway: CaptureGatewayImpl

    @BeforeEach
    fun start() {
        server.start()
        val client = OkHttpClient.Builder().retryOnConnectionFailure(false).build()
        val api = khepriRetrofit(server.url("/").toString(), client).create(CaptureApi::class.java)
        gateway = CaptureGatewayImpl(api, immediateAccountWrites(), bus)
    }

    @AfterEach fun stop() = server.close()

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(
            MockResponse.Builder().code(code).addHeader("Content-Type", "application/json").body(body).build()
        )

    private fun golden(name: String): String =
        requireNotNull(javaClass.getResource("/$name.golden.json")) { name }.readText()

    private fun sent() =
        requireNotNull(server.takeRequest(1, TimeUnit.SECONDS)).let { request ->
            request.url.encodedPath to Json.parseToJsonElement(request.body?.utf8().orEmpty()).jsonObject
        }

    /** 150 and 150.0 are one number to the server. */
    private fun plain(json: JsonElement) = json.toString().replace(Regex("""\.0(?=[,}\]])"""), "")

    private fun <T> Outcome<T>.value(): T = (this as Outcome.Ok).value

    @Test
    fun `an item goes back as it came`() = runTest {
        answer(golden("parse"))
        answer(golden("commit"))
        val reading = gateway.parse("2L water, a bit of chicken, meditated").value()
        assertEquals(listOf("water", "food", "habit"), reading.items.map { it.kind })
        assertEquals(listOf(false, true, false), reading.items.map { it.uncertain })
        assertEquals("You are not keeping a habit called \"Meditate\".", reading.items[2].problem)
        assertEquals(listOf("went for a long walk by the river"), reading.unparsed)
        gateway.commit(reading, listOf(0, 1))
        assertEquals("/api/v1/capture/parse", sent().first)
        val (path, body) = sent()
        assertEquals("/api/v1/capture/commit", path)
        val items = Json.parseToJsonElement(golden("parse")).jsonObject.getValue("items").jsonArray
        assertEquals(plain(JsonArray(items.take(2))), plain(body.getValue("items")))
    }

    @Test
    fun `what was passed over counts as not saved, and the day and nutrition reload`() = runTest {
        answer(golden("parse"))
        answer(golden("commit"))
        val reading = gateway.parse("2L water").value()
        assertEquals(CaptureOutcome(written = 1, failed = 2), gateway.commit(reading, listOf(0)).value())
        assertEquals(listOf(DataScope.Day, DataScope.Nutrition), bus.emitted)
    }

    @Test
    fun `nothing saved reloads nothing`() = runTest {
        answer(golden("parse"))
        answer("""{"written":0,"failed":1,"outcomes":[]}""")
        answer("""{"error":"there is nothing to log"}""", code = 500)
        val reading = gateway.parse("2L water").value()
        assertEquals(CaptureOutcome(written = 0, failed = 1), gateway.commit(reading, listOf(0)).value())
        assertEquals(true, (gateway.commit(reading, listOf(0)) as Outcome.Err).error is AppError.Server)
        assertEquals(emptyList<DataScope>(), bus.emitted)
    }

    @Test
    fun `an item of a kind this build does not know is not understood rather than sent`() = runTest {
        answer("""{"items":[{"kind":"mood_ring","source":"feeling blue"}],"unparsed":["and so on"]}""")
        val reading = gateway.parse("feeling blue and so on").value()
        assertEquals(0, reading.items.size)
        assertEquals(listOf("and so on", "feeling blue"), reading.unparsed)
        assertEquals(JsonPrimitive("feeling blue and so on"), sent().second["text"])
    }
}
