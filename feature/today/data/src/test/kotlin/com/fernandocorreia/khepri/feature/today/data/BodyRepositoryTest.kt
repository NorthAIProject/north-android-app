package com.fernandocorreia.khepri.feature.today.data

import com.fernandocorreia.khepri.core.api.endpoint.HealthApi
import com.fernandocorreia.khepri.core.api.endpoint.SettingsApi
import com.fernandocorreia.khepri.core.api.endpoint.SorenessApi
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import com.fernandocorreia.khepri.feature.today.data.repository.BodyRepositoryImpl
import com.fernandocorreia.khepri.feature.today.domain.model.BodyEntry
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class BodyRepositoryTest {
    private val server = MockWebServer().also { it.start() }
    private val retrofit = khepriRetrofit(server.url("/").toString(), OkHttpClient())
    private val repository =
        BodyRepositoryImpl(
            retrofit.create(SorenessApi::class.java),
            retrofit.create(SettingsApi::class.java),
            retrofit.create(HealthApi::class.java),
        )

    @AfterEach fun stop() = server.close()

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(
            MockResponse.Builder().code(code).addHeader("Content-Type", "application/json").body(body).build()
        )

    private fun sent(entry: BodyEntry, answer: String): String = runBlocking {
        answer(answer)
        assertEquals(Outcome.Ok(Unit), repository.log(entry))
        val request = server.takeRequest()
        "${request.method} ${request.target.removePrefix("/api/v1/")} ${request.body?.utf8().orEmpty()}".trim()
    }

    @Test
    fun `each entry sends what iOS sends`() {
        val soreness = Goldens.text("soreness")
        assertEquals("""PUT soreness/quads {"severity":2}""", sent(BodyEntry.Sore("quads", 2), soreness))
        assertEquals("DELETE soreness/lower_back", sent(BodyEntry.ClearSore("lower_back"), soreness))
        assertEquals(
            """PUT settings/target-weight {"targetWeightKg":72.5}""",
            sent(BodyEntry.TargetWeight(72.5), """{"targetWeightKg":72.5}"""),
        )
        // The server reads a target that is not there as none.
        assertEquals("PUT settings/target-weight {}", sent(BodyEntry.TargetWeight(null), """{"targetWeightKg":null}"""))
        assertEquals(
            """POST health/blood-pressure {"systolic":122,"diastolic":79}""",
            sent(BodyEntry.Pressure(122, 79), Goldens.text("health-sync")),
        )
    }

    @Test
    fun `a refusal carries the server's words, and nothing is sent twice`() = runBlocking {
        val fields = """{"targetWeightKg":"Enter a weight between 20 and 400 kg."}"""
        answer("""{"error":{"code":"validation","message":"Check the form.","fields":$fields}}""", 422)
        val error = (repository.log(BodyEntry.TargetWeight(500.0)) as Outcome.Err).error as AppError.FieldValidation
        assertEquals("Enter a weight between 20 and 400 kg.", error.fields["targetWeightKg"])
        assertEquals(1, server.requestCount)
    }
}
