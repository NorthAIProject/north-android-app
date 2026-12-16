package com.fernandocorreia.khepri.feature.coach.data

import com.fernandocorreia.khepri.core.api.endpoint.MemoriesApi
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import com.fernandocorreia.khepri.feature.coach.data.repository.MemoryRepositoryImpl
import com.fernandocorreia.khepri.feature.coach.domain.model.MemoryChange
import com.fernandocorreia.khepri.feature.coach.domain.model.MemoryDraft
import com.fernandocorreia.khepri.feature.coach.domain.model.MemoryUse
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class MemoryRepositoryImplTest {
    private val server = MockWebServer()
    private lateinit var repository: MemoryRepositoryImpl

    @Before
    fun start() {
        server.start()
        val client = OkHttpClient.Builder().retryOnConnectionFailure(false).build()
        repository =
            MemoryRepositoryImpl(khepriRetrofit(server.url("/").toString(), client).create(MemoriesApi::class.java))
    }

    @After fun stop() = server.close()

    @Test
    fun `the list maps the golden, a pending one and a pinned one kept`() = runTest {
        answer(golden())
        val list = (repository.memories() as Outcome.Ok).value
        assertEquals(listOf("injury" to MemoryUse.WhenRelevant), list.pending.map { it.category to it.use })
        assertEquals(listOf("preference" to MemoryUse.Always), list.remembered.map { it.category to it.use })
        assertEquals(8, list.categories.size)
        assertEquals("/api/v1/memories", server.takeRequest().target)
    }

    @Test
    fun `each use goes to its flag, and When Relevant clears excluded, which clears both`() = runTest {
        val expected =
            mapOf(
                MemoryUse.Always to ("/api/v1/memories/m1/pinned" to "{\"value\":true}"),
                MemoryUse.Never to ("/api/v1/memories/m1/excluded" to "{\"value\":true}"),
                MemoryUse.WhenRelevant to ("/api/v1/memories/m1/excluded" to "{\"value\":false}"),
            )
        expected.forEach { (use, call) ->
            answer(memory())
            assertEquals(Outcome.Ok(Unit), repository.change(MemoryChange.Use("m1", use)))
            val request = server.takeRequest()
            assertEquals("PUT", request.method)
            assertEquals(call, request.target to request.body?.utf8())
        }
    }

    @Test
    fun `add and edit send the trimmed text, keep and discard post, forget deletes`() = runTest {
        val draft = MemoryDraft("injury", "  Left knee, no deep squats  ")
        answer(memory(), code = 201)
        repository.change(MemoryChange.Add(draft))
        answer(memory())
        repository.change(MemoryChange.Edit("m1", draft))
        answer(memory())
        repository.change(MemoryChange.Keep("m1"))
        answer(memory())
        repository.change(MemoryChange.Discard("m1"))
        server.enqueue(MockResponse.Builder().code(204).build())
        assertEquals(Outcome.Ok(Unit), repository.change(MemoryChange.Forget("m1")))
        val body = "{\"category\":\"injury\",\"content\":\"Left knee, no deep squats\"}"
        assertEquals("POST /api/v1/memories $body", server.takeRequest().line())
        assertEquals("PUT /api/v1/memories/m1 $body", server.takeRequest().line())
        assertEquals("POST /api/v1/memories/m1/approve ", server.takeRequest().line())
        assertEquals("POST /api/v1/memories/m1/reject ", server.takeRequest().line())
        assertEquals("DELETE /api/v1/memories/m1 ", server.takeRequest().line())
    }

    @Test
    fun `a refused draft answers the server's field message, a gone memory NotFound`() = runTest {
        answer(
            "{\"error\":{\"message\":\"Request body failed validation\"," +
                "\"fields\":{\"content\":\"Make it specific\"}}}",
            code = 422,
        )
        val refused = repository.change(MemoryChange.Add(MemoryDraft("general", "short")))
        assertTrue(refused.toString(), (refused as Outcome.Err).error is AppError.FieldValidation)
        answer("{\"error\":{\"message\":\"gone\"}}", code = 404)
        val gone = repository.change(MemoryChange.Keep("m9"))
        assertTrue(gone.toString(), (gone as Outcome.Err).error is AppError.NotFound)
    }

    private fun mockwebserver3.RecordedRequest.line() = "$method $target ${body?.utf8().orEmpty()}"

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(
            MockResponse.Builder().code(code).addHeader("Content-Type", "application/json").body(body).build()
        )

    private fun golden(): String = requireNotNull(javaClass.getResource("/memories.golden.json")).readText()

    private fun memory() =
        "{\"id\":\"m1\",\"category\":\"injury\",\"content\":\"Left knee, no deep squats\"," +
            "\"status\":\"approved\",\"pinned\":false,\"excluded\":false,\"source\":\"user\"," +
            "\"createdAt\":\"2026-12-13T10:00:00Z\"}"
}
