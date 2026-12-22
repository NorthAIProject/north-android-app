package com.fernandocorreia.khepri.feature.planimport.data

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.core.model.PlanKind
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import com.fernandocorreia.khepri.core.network.multipart.PickedFileBodies
import com.fernandocorreia.khepri.feature.planimport.data.repository.PlanImportRepositoryImpl
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealSave
import com.fernandocorreia.khepri.feature.planimport.domain.model.PlanDrafts
import com.fernandocorreia.khepri.feature.planimport.domain.model.PlanOverage
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import retrofit2.create

/** The real requests and answers, against a stub server. */
class PlanImportRepositoryImplTest {
    private val server = MockWebServer()
    private val file = PickedFile("content://plan", "plano.pdf", "application/pdf", 3)
    private lateinit var repository: PlanImportRepositoryImpl

    private val drafts = resource("plan-import-drafts.json")
    private val sent = Json.parseToJsonElement(drafts).jsonObject

    @BeforeEach
    fun start() {
        server.start()
        val retrofit = khepriRetrofit(server.url("/").toString(), OkHttpClient())
        repository =
            PlanImportRepositoryImpl(
                retrofit.create(),
                retrofit.create(),
                retrofit.create(),
                PickedFileBodies { _, type -> "pdf".toRequestBody(type) },
            )
    }

    @AfterEach fun stop() = server.close()

    private fun resource(name: String) = checkNotNull(javaClass.classLoader?.getResource(name)).readText()

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(
            MockResponse.Builder().code(code).setHeader("Content-Type", "application/json").body(body).build()
        )

    private fun RecordedRequest.json(): JsonElement = Json.parseToJsonElement(body?.utf8().orEmpty())

    private suspend fun parsed(): PlanDrafts {
        answer(drafts)
        val found = repository.parse(file, PlanKind.Meal)
        server.takeRequest()
        return (found as Outcome.Ok).value
    }

    private suspend fun meal() = requireNotNull(parsed().meal)

    @Test
    fun `a file goes up as the part named file, with the kind the screen is about`() = runTest {
        answer(drafts)
        val found = (repository.parse(file, PlanKind.Meal) as Outcome.Ok).value
        val request = server.takeRequest()
        assertEquals("POST /api/v1/plans/import/parse?expect=meal", "${request.method} ${request.target}")
        val body = request.body?.utf8().orEmpty()
        assertTrue("name=\"file\"; filename=\"plano.pdf\"" in body, body)
        assertTrue("Content-Type: application/pdf" in body, body)
        assertEquals("The meal plan on page 3 could not be read.", found.unread)
        assertEquals("Plano de força", found.workout?.name)

        answer(drafts)
        repository.parse(file, PlanKind.Workout)
        assertEquals("/api/v1/plans/import/parse?expect=workout", server.takeRequest().target)
    }

    @Test
    fun `an answer without a plan is not one`() = runTest {
        answer("{}")
        assertEquals(Outcome.Err(AppError.InvalidResponse), repository.parse(file, PlanKind.Meal))
    }

    @Test
    fun `an untouched workout goes back exactly as it came`() = runTest {
        val workout = requireNotNull(parsed().workout)
        answer("""{"planId":"p1"}""", 201)
        assertEquals(Outcome.Ok(Unit), repository.saveWorkout(workout))
        val request = server.takeRequest()
        assertEquals("/api/v1/training/import", request.target)
        assertEquals(sent["workout"], request.json())
    }

    @Test
    fun `an untouched meal plan goes back exactly as it came, absent fields absent`() = runTest {
        val meal = meal()
        answer(sent.getValue("meal").toString())
        val preview = (repository.previewMeal(meal) as Outcome.Ok).value
        assertEquals(sent["meal"], server.takeRequest().json())
        assertEquals(meal, preview.keepingIds(meal))
    }

    @Test
    fun `a save sends the draft and whether going over was confirmed`() = runTest {
        val meal = meal()
        answer("""{"planId":"p1"}""", 201)
        assertEquals(Outcome.Ok(MealSave.Saved), repository.saveMeal(meal, confirmOverage = true))
        val body = server.takeRequest().json().jsonObject
        assertEquals(JsonPrimitive(true), body["confirmOverage"])
        assertEquals(sent["meal"], body["draft"])
    }

    @Test
    fun `days over their target come back as the overage`() = runTest {
        val meal = meal()
        answer(resource("nutrition-overage.golden.json"), 409)
        val over = ((repository.saveMeal(meal, false) as Outcome.Ok).value as MealSave.Over).overage
        assertTrue(over.canConfirm)
        assertEquals(1, over.days.single().weekday)
        assertEquals(listOf(PlanOverage.Excess(PlanOverage.Macro.Carbs, 14, 54, 40)), over.days.single().excesses)
    }

    @Test
    fun `a refusal keeps its reason and the corrected draft`() = runTest {
        val meal = meal()
        val corrected = JsonObject(sent.getValue("meal").jsonObject + ("name" to JsonPrimitive("Checked")))
        answer("""{"error":{"message":"Invalid","fields":{"plan":"Fix Monday."}},"draft":$corrected}""", 422)
        val refused = (repository.saveMeal(meal, false) as Outcome.Ok).value as MealSave.Refused
        assertEquals(AppError.FieldValidation("Invalid", mapOf("plan" to "Fix Monday.")), refused.error)
        assertEquals("Checked", refused.draft.name)
    }

    @Test
    fun `a refusal without a draft, or any other failure, is only an error`() = runTest {
        val meal = meal()
        answer("""{"error":{"message":"Invalid","fields":{"plan":"Fix Monday."}}}""", 422)
        val refused = repository.saveMeal(meal, false)
        assertEquals(Outcome.Err(AppError.FieldValidation("Invalid", mapOf("plan" to "Fix Monday."))), refused)
        answer("""{"error":{"message":"Busy"}}""", 409)
        assertEquals(Outcome.Err(AppError.Conflict("Busy", null)), repository.saveMeal(meal, false))
        assertNull(server.takeRequest().url.query)
    }

    @Test
    fun `an unreadable file says why`() = runTest {
        val why = mapOf("file" to "This PDF is password-protected.")
        answer("""{"error":{"message":"Invalid upload.","fields":{"file":"This PDF is password-protected."}}}""", 422)
        val refused = Outcome.Err(AppError.FieldValidation("Invalid upload.", why))
        assertEquals(refused, repository.parse(file, PlanKind.Workout))
    }
}
