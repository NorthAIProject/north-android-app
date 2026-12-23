package com.fernandocorreia.khepri.feature.checkins.data

import com.fernandocorreia.khepri.core.api.endpoint.InboxApi
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import com.fernandocorreia.khepri.feature.checkins.data.repository.InboxRepositoryImpl
import com.fernandocorreia.khepri.feature.checkins.domain.model.Inbox
import com.fernandocorreia.khepri.feature.checkins.domain.model.InboxFiling
import com.fernandocorreia.khepri.feature.checkins.domain.model.InboxItem
import com.fernandocorreia.khepri.feature.checkins.domain.model.InboxSuggestion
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

class InboxRepositoryImplTest {
    private val server = MockWebServer()
    private lateinit var repository: InboxRepositoryImpl

    @BeforeEach
    fun start() {
        server.start()
        val client = OkHttpClient.Builder().retryOnConnectionFailure(false).build()
        repository =
            InboxRepositoryImpl(khepriRetrofit(server.url("/").toString(), client).create(InboxApi::class.java))
    }

    @AfterEach fun stop() = server.close()

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(
            MockResponse.Builder().code(code).addHeader("Content-Type", "application/json").body(body).build()
        )

    private fun golden(name: String): String =
        requireNotNull(javaClass.getResource("/$name.golden.json")) { name }.readText()

    private fun sent(): Pair<String, String> {
        val request = requireNotNull(server.takeRequest(1, TimeUnit.SECONDS))
        return request.url.encodedPath to request.body?.utf8().orEmpty()
    }

    private suspend fun suggested(suggestion: String): InboxSuggestion? {
        answer(
            """{"items":[{"id":"i","text":"t","source":"app","createdAt":"2026-10-02T09:30:00Z",""" +
                """"suggestion":$suggestion}],"open":1}"""
        )
        return (repository.inbox() as Outcome.Ok).value.items.single().suggestion
    }

    @Test
    fun `what waits maps with where the coach would file it`() = runTest {
        answer(golden("inbox"))
        val goal = InboxFiling.Goal("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa", "Run a half marathon")
        val inbox =
            Inbox(
                listOf(
                    InboxItem(
                        "11111111-1111-1111-1111-111111111111",
                        "Ran 12 km, the knee felt fine",
                        InboxSuggestion(goal, "It is progress on your half marathon."),
                    ),
                    InboxItem(
                        "22222222-2222-2222-2222-222222222222",
                        "https://example.com/zone-2 — read later",
                        suggestion = null,
                    ),
                ),
                open = 2,
            )
        assertEquals(Outcome.Ok(inbox), repository.inbox())
    }

    @Test
    fun `a place that cannot be filed in is not offered, its reason is`() = runTest {
        assertEquals(InboxSuggestion(null, "w"), suggested("""{"destination":"attic","why":"w"}"""))
        assertEquals(InboxSuggestion(null, "w"), suggested("""{"destination":"goal_note","why":"w"}"""))
        assertEquals(
            InboxSuggestion(InboxFiling.Knowledge("Zone 2"), "w"),
            suggested("""{"destination":"knowledge","title":"Zone 2","why":"w"}"""),
        )
    }

    @Test
    fun `each write sends what iOS sends`() = runTest {
        answer(golden("inbox-item"), code = 201)
        repeat(3) { answer(golden("inbox-item")) }
        server.enqueue(MockResponse.Builder().code(204).build())
        assertEquals(Outcome.Ok(Unit), repository.add("Read later"))
        repository.file("i", InboxFiling.Goal("g1", "Run"))
        repository.file("i", InboxFiling.Knowledge("Zone 2"))
        repository.file("i", InboxFiling.Journal)
        assertEquals(Outcome.Ok(Unit), repository.dismiss("i"))
        val expected =
            listOf(
                "/api/v1/inbox" to """{"text":"Read later","source":"app"}""",
                "/api/v1/inbox/i/file" to """{"destination":"goal_note","goalId":"g1"}""",
                "/api/v1/inbox/i/file" to """{"destination":"knowledge","title":"Zone 2"}""",
                "/api/v1/inbox/i/file" to """{"destination":"journal"}""",
            )
        expected.forEach { (path, body) ->
            val request = sent()
            assertEquals(path, request.first)
            assertEquals(Json.parseToJsonElement(body), Json.parseToJsonElement(request.second))
        }
        assertEquals("/api/v1/inbox/i/dismiss" to "", sent())
    }
}
