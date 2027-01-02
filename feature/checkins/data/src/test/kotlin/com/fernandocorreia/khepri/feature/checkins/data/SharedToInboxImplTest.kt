package com.fernandocorreia.khepri.feature.checkins.data

import com.fernandocorreia.khepri.core.api.endpoint.InboxApi
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.checkins.data.repository.SharedToInboxImpl
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class SharedToInboxImplTest {
    private val server = MockWebServer()
    private lateinit var inbox: SharedToInboxImpl

    @BeforeEach
    fun start() {
        server.start()
        val client = OkHttpClient.Builder().retryOnConnectionFailure(false).build()
        val api = khepriRetrofit(server.url("/").toString(), client).create(InboxApi::class.java)
        inbox = SharedToInboxImpl(api, immediateAccountWrites())
    }

    @AfterEach fun stop() = server.close()

    private fun answer(body: String, code: Int) =
        server.enqueue(
            MockResponse.Builder().code(code).addHeader("Content-Type", "application/json").body(body).build()
        )

    @Test
    fun `what was shared is sent as shared`() = runTest {
        answer(requireNotNull(javaClass.getResource("/inbox-item.golden.json")).readText(), code = 201)
        assertEquals(Outcome.Ok(Unit), inbox.add("https://example.com/zone-2"))
        val request = requireNotNull(server.takeRequest(1, TimeUnit.SECONDS))
        assertEquals("POST /api/v1/inbox", "${request.method} ${request.url.encodedPath}")
        assertEquals(
            Json.parseToJsonElement("""{"text":"https://example.com/zone-2","source":"share"}"""),
            Json.parseToJsonElement(request.body?.utf8().orEmpty()),
        )
    }

    @Test
    fun `a text that is too long is refused in the server's words, and sent once`() = runTest {
        answer("""{"error":{"message":"Too long","fields":{"text":"Keep it under 4000 characters"}}}""", code = 422)
        assertEquals(
            Outcome.Err(AppError.FieldValidation("Too long", mapOf("text" to "Keep it under 4000 characters"))),
            inbox.add("a".repeat(4001)),
        )
        assertEquals(1, server.requestCount)
    }
}
