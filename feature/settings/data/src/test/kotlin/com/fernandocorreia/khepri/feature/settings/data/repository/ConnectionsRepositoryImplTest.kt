package com.fernandocorreia.khepri.feature.settings.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.SettingsApi
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import com.fernandocorreia.khepri.feature.settings.domain.model.AgentKind
import com.fernandocorreia.khepri.feature.settings.domain.model.CalendarConnection
import com.fernandocorreia.khepri.feature.settings.domain.model.CalendarLink
import com.fernandocorreia.khepri.feature.settings.domain.model.ToolOutcome
import com.fernandocorreia.khepri.feature.settings.domain.repository.UNKNOWN_VALUE
import java.time.Instant
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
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

class ConnectionsRepositoryImplTest {
    private val server = MockWebServer()
    private lateinit var agents: AgentsRepositoryImpl
    private lateinit var telegram: TelegramRepositoryImpl
    private lateinit var calendar: CalendarRepositoryImpl

    @BeforeEach
    fun start() {
        server.start()
        val client = OkHttpClient.Builder().retryOnConnectionFailure(false).build()
        val api = khepriRetrofit(server.url("/").toString(), client).create(SettingsApi::class.java)
        agents = AgentsRepositoryImpl(api)
        telegram = TelegramRepositoryImpl(api)
        calendar = CalendarRepositoryImpl(api)
    }

    @AfterEach fun stop() = server.close()

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(
            MockResponse.Builder().code(code).addHeader("Content-Type", "application/json").body(body).build()
        )

    private fun noContent() = server.enqueue(MockResponse.Builder().code(204).build())

    private fun golden(name: String): String =
        requireNotNull(javaClass.getResource("/$name.golden.json")) { name }.readText()

    private fun sent(): Pair<RecordedRequest, JsonObject> {
        val request = requireNotNull(server.takeRequest(1, TimeUnit.SECONDS))
        val text = request.body?.utf8().orEmpty()
        return request to if (text.isEmpty()) JsonObject(emptyMap()) else Json.parseToJsonElement(text).jsonObject
    }

    @Test
    fun `connections read each agent and the connector URL`() = runTest {
        answer(golden("connections"))
        val list = (agents.connections() as Outcome.Ok).value
        assertEquals("/api/v1/settings/connections", sent().first.url.encodedPath)
        assertEquals("https://kheprios.com/mcp", list.connectorUrl)
        val laptop = list.connections.single()
        assertEquals("Laptop", laptop.name)
        assertEquals(AgentKind.ClaudeCode, laptop.kind)
        assertEquals(Instant.parse("2026-09-24T07:15:00Z"), laptop.lastUsedAt)
    }

    @Test
    fun `a kind this build does not know, and a field it does not know, still read`() = runTest {
        answer(
            golden("connections")
                .replace("\"kind\": \"claude_code\"", "\"kind\": \"gemini_cli\"")
                .replace("\"connectorUrl\"", "\"museMessage\": \"Create a custom connector.\", \"connectorUrl\"")
        )
        val laptop = (agents.connections() as Outcome.Ok).value.connections.single()
        assertEquals(AgentKind.Unknown, laptop.kind)
        assertEquals("Claude Code", laptop.kindLabel)
    }

    @Test
    fun `creating an agent sends its name and kind, and the token never prints`() = runTest {
        answer(golden("connection-created"))
        val created = (agents.create("Laptop", AgentKind.Codex) as Outcome.Ok).value
        val (request, body) = sent()
        assertEquals("POST", request.method)
        assertEquals(JsonObject(mapOf("name" to JsonPrimitive("Laptop"), "kind" to JsonPrimitive("codex"))), body)
        assertEquals("nk_live_ab12-example-token", created.token)
        assertEquals("https://kheprios.com/mcp", created.endpoint)
        assertFalse(created.toString().contains(created.token))
        assertFalse(created.config?.let { created.toString().contains(it) } ?: false)
    }

    @Test
    fun `an unknown kind is never sent`() = runTest {
        val refused = agents.create("Laptop", AgentKind.Unknown)
        assertEquals(UNKNOWN_VALUE, ((refused as Outcome.Err).error as AppError.FieldValidation).message)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `revoking takes a 204 on the agent's path`() = runTest {
        noContent()
        assertEquals(Outcome.Ok(Unit), agents.revoke("12121212"))
        val request = sent().first
        assertEquals("DELETE", request.method)
        assertEquals("/api/v1/settings/connections/12121212", request.url.encodedPath)
    }

    @Test
    fun `activity reads each tool call, and an outcome this build does not know reads as unknown`() = runTest {
        answer(golden("activity"))
        val call = (agents.activity() as Outcome.Ok).value.single()
        assertEquals("log_check_in", call.tool)
        assertEquals("coach", call.surface)
        assertEquals(ToolOutcome.Executed, call.outcome)
        sent()
        answer(golden("activity").replace("\"executed\"", "\"vetoed\""))
        assertEquals(ToolOutcome.Unknown, (agents.activity() as Outcome.Ok).value.single().outcome)
    }

    @Test
    fun `Telegram reads, issues a code, and unlinks with a 204`() = runTest {
        answer(golden("telegram"))
        val settings = (telegram.telegram() as Outcome.Ok).value
        assertTrue(settings.linked)
        assertEquals("khepri_bot", settings.botUsername)
        sent()
        answer("""{"code":"ABC123","deepLink":"https://t.me/khepri_bot?start=ABC123"}""")
        assertEquals("ABC123", (telegram.issueCode() as Outcome.Ok).value.code)
        assertEquals("POST", sent().first.method)
        noContent()
        assertEquals(Outcome.Ok(Unit), telegram.unlink())
        assertEquals("DELETE", sent().first.method)
    }

    @Test
    fun `a calendar connects with a blank token sent absent, and disconnects with a 204`() = runTest {
        answer(golden("calendar"))
        val settings = (calendar.calendar() as Outcome.Ok).value
        assertEquals(CalendarConnection("https://calendar.example.com/mcp", "ok"), settings.connected)
        sent()
        answer(golden("calendar"))
        calendar.connect(CalendarLink("https://calendar.example.com/mcp", ""))
        val (request, body) = sent()
        assertEquals("PUT", request.method)
        assertEquals(setOf("endpoint"), body.keys)
        answer(golden("calendar"))
        calendar.connect(CalendarLink("https://calendar.example.com/mcp", "token-under-test"))
        assertEquals(setOf("endpoint", "token"), sent().second.keys)
        assertFalse(CalendarLink("x", "token-under-test").toString().contains("token-under-test"))
        noContent()
        assertEquals(Outcome.Ok(Unit), calendar.disconnect())
    }
}
