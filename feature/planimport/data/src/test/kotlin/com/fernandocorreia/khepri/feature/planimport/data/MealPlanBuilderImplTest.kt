package com.fernandocorreia.khepri.feature.planimport.data

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import com.fernandocorreia.khepri.feature.planimport.data.repository.MealPlanBuilderImpl
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealIntake
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealIntakeStart
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import retrofit2.create

class MealPlanBuilderImplTest {
    private val server = MockWebServer()
    private lateinit var builder: MealPlanBuilderImpl
    private val answers =
        """{"objective":"cutting","days":2,"mealsPerDay":3,"planType":"low_carb","exclusions":["dairy"],"notes":""}"""
    private val intake = MealIntake("cutting", 2, 3, "low_carb", listOf("dairy"), "")

    @BeforeEach
    fun start() {
        server.start()
        builder = MealPlanBuilderImpl(khepriRetrofit(server.url("/").toString(), OkHttpClient()).create())
    }

    @AfterEach fun stop() = server.close()

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(
            MockResponse.Builder().code(code).setHeader("Content-Type", "application/json").body(body).build()
        )

    @Test
    fun `the last answers are read, or none`() = runTest {
        answer("""{"intake":$answers,"hasTarget":true}""")
        assertEquals(Outcome.Ok(MealIntakeStart(hasTarget = true, intake)), builder.start())
        assertEquals("/api/v1/nutrition/plans/intake", server.takeRequest().target)
        answer("""{"intake":null,"hasTarget":false}""")
        assertEquals(Outcome.Ok(MealIntakeStart(hasTarget = false, null)), builder.start())
    }

    @Test
    fun `the answers go up as they are, and a draft comes back`() = runTest {
        val drafts = checkNotNull(javaClass.classLoader?.getResource("plan-import-drafts.json")).readText()
        answer(Json.parseToJsonElement(drafts).jsonObject.getValue("meal").toString())
        val draft = (builder.build(intake) as Outcome.Ok).value
        assertEquals(true, draft.days.isNotEmpty())
        val request = server.takeRequest()
        assertEquals("POST /api/v1/nutrition/plans/generate", "${request.method} ${request.target}")
        assertEquals(Json.parseToJsonElement(answers), Json.parseToJsonElement(request.body?.utf8().orEmpty()))
    }

    @Test
    fun `a build no model managed says so in the server's words`() = runTest {
        answer("""{"error":{"message":"The coach could not build a plan that fits."}}""", code = 503)
        val error = (builder.build(intake) as Outcome.Err).error as AppError.Server
        assertEquals("The coach could not build a plan that fits.", error.message)
    }
}
