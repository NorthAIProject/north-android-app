package com.fernandocorreia.khepri.feature.coach.data

import com.fernandocorreia.khepri.core.api.endpoint.DecisionsApi
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import com.fernandocorreia.khepri.feature.coach.data.repository.DecisionRepositoryImpl
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionCalibration
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionDraft
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionHeld
import java.time.Instant
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class DecisionRepositoryImplTest {
    private val server = MockWebServer()
    private lateinit var repository: DecisionRepositoryImpl

    @Before
    fun start() {
        server.start()
        val client = OkHttpClient.Builder().retryOnConnectionFailure(false).build()
        repository =
            DecisionRepositoryImpl(khepriRetrofit(server.url("/").toString(), client).create(DecisionsApi::class.java))
    }

    @After fun stop() = server.close()

    @Test
    fun `the list and the calibration map their goldens`() = runTest {
        answer(golden("decisions"))
        val decision = (repository.decisions() as Outcome.Ok).value.single()
        assertEquals("Run the half in December or March", decision.title)
        assertEquals(DecisionHeld.Yes, decision.held)
        assertEquals(Instant.parse("2026-09-20T12:00:00Z"), decision.decidedAt)
        answer(golden("decision-calibration"))
        val calibration = (repository.calibration() as Outcome.Ok).value
        assertEquals(DecisionCalibration(4, 2, 1), calibration)
        assertEquals(7, calibration.revisited)
        assertEquals(
            listOf("/api/v1/decisions", "/api/v1/decisions/calibration"),
            List(2) { server.takeRequest().target },
        )
    }

    @Test
    fun `a held value this build does not know reads as not looked back on`() = runTest {
        answer(decision(held = "\"mostly\""))
        assertNull((repository.decision("d1") as Outcome.Ok).value.held)
        assertEquals("/api/v1/decisions/d1", server.takeRequest().target)
    }

    @Test
    fun `a new one sends its words trimmed and held empty, an edit sends held back`() = runTest {
        answer(decision(), code = 201)
        repository.create(DecisionDraft(title = "  Morning runs  ", options = "Mornings or evenings "))
        val created = server.takeRequest()
        assertEquals("POST /api/v1/decisions", "${created.method} ${created.target}")
        assertEquals(
            "{\"title\":\"Morning runs\",\"options\":\"Mornings or evenings\",\"rationale\":\"\"," +
                "\"outcome\":\"\",\"held\":\"\"}",
            created.body?.utf8(),
        )
        answer(decision())
        repository.update("d1", DecisionDraft(title = "Morning runs", held = DecisionHeld.Partly))
        val updated = server.takeRequest()
        assertEquals("PUT /api/v1/decisions/d1", "${updated.method} ${updated.target}")
        assertEquals(true, updated.body?.utf8()?.contains("\"held\":\"partly\""))
    }

    @Test
    fun `a delete takes its 204`() = runTest {
        server.enqueue(MockResponse.Builder().code(204).build())
        assertEquals(Outcome.Ok(Unit), repository.delete("d1"))
        assertEquals("DELETE /api/v1/decisions/d1", server.takeRequest().let { "${it.method} ${it.target}" })
    }

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(
            MockResponse.Builder().code(code).addHeader("Content-Type", "application/json").body(body).build()
        )

    private fun golden(name: String): String = requireNotNull(javaClass.getResource("/$name.golden.json")).readText()

    private fun decision(held: String = "null") =
        "{\"id\":\"d1\",\"title\":\"Morning runs\",\"options\":\"\",\"rationale\":\"\",\"outcome\":\"\"," +
            "\"decidedAt\":\"2026-12-01T08:00:00Z\",\"held\":$held}"
}
