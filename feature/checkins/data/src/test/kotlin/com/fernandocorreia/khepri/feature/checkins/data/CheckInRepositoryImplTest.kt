package com.fernandocorreia.khepri.feature.checkins.data

import com.fernandocorreia.khepri.core.api.endpoint.CheckInsApi
import com.fernandocorreia.khepri.core.api.endpoint.GoalsApi
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import com.fernandocorreia.khepri.feature.checkins.data.repository.CheckInRepositoryImpl
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInCelebration
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInDayState.Checked
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInDayState.Rest
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInDayState.Upcoming
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInForm
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInMoment
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInReply
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInStreak
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckIns
import com.fernandocorreia.khepri.feature.checkins.domain.model.GoalOption
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.OkHttpClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class CheckInRepositoryImplTest {
    private val server = MockWebServer()
    private lateinit var repository: CheckInRepositoryImpl

    @BeforeEach
    fun start() {
        server.start()
        val client = OkHttpClient.Builder().retryOnConnectionFailure(false).build()
        val retrofit = khepriRetrofit(server.url("/").toString(), client)
        repository =
            CheckInRepositoryImpl(retrofit.create(CheckInsApi::class.java), retrofit.create(GoalsApi::class.java))
    }

    @AfterEach fun stop() = server.close()

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(
            MockResponse.Builder().code(code).addHeader("Content-Type", "application/json").body(body).build()
        )

    private fun golden(name: String): String =
        requireNotNull(javaClass.getResource("/$name.golden.json")) { name }.readText()

    private fun sent(): Pair<RecordedRequest, JsonObject> {
        val request = requireNotNull(server.takeRequest(1, TimeUnit.SECONDS))
        return request to Json.parseToJsonElement(request.body?.utf8().orEmpty()).jsonObject
    }

    private val plain = CheckInForm(4, 3, null, null, emptyList(), null, "", "", "")

    @Test
    fun `a plain check-in sends what iOS sends, with source android, and no nulls`() = runTest {
        answer(golden("check-in-saved"))
        repository.saveToday(plain)
        val (request, body) = sent()
        assertEquals("PUT", request.method)
        assertEquals("/api/v1/check-ins/today", request.url.encodedPath)
        assertEquals(setOf("mood", "energy", "wins", "challenges", "notes", "tags", "source"), body.keys)
        assertEquals(JsonPrimitive("android"), body["source"])
        assertEquals(JsonPrimitive(""), body["wins"])
        assertEquals(JsonArray(emptyList()), body["tags"])
    }

    @Test
    fun `a full check-in sends every field`() = runTest {
        answer(golden("check-in-saved"))
        repository.saveToday(CheckInForm(2, 5, 4, 1, listOf("travel"), "g1", "Ran", "Rain", "Tired"))
        val (_, body) = sent()
        val expected =
            mapOf(
                "mood" to JsonPrimitive(2),
                "energy" to JsonPrimitive(5),
                "stress" to JsonPrimitive(4),
                "sleepQuality" to JsonPrimitive(1),
                "tags" to JsonArray(listOf(JsonPrimitive("travel"))),
                "relatedGoalId" to JsonPrimitive("g1"),
                "wins" to JsonPrimitive("Ran"),
                "challenges" to JsonPrimitive("Rain"),
                "notes" to JsonPrimitive("Tired"),
                "source" to JsonPrimitive("android"),
            )
        assertEquals(JsonObject(expected), body)
    }

    @Test
    fun `the save that created today celebrates, an edit does not`() = runTest {
        answer(golden("check-in-saved"))
        answer(golden("check-in-saved-edit"))
        val created = repository.saveToday(plain).value()
        val edited = repository.saveToday(plain).value()
        assertEquals(
            CheckInCelebration(CheckInMoment("comeback", "A fresh start", "New run. Your best is 23 days.")),
            created.celebration,
        )
        assertNull(edited.celebration)
    }

    @Test
    fun `a rejected field maps to FieldValidation and is not retried`() = runTest {
        answer("""{"error":{"message":"Check the form","fields":{"mood":"must be 1 to 5"}}}""", code = 422)
        assertEquals(
            Outcome.Err(AppError.FieldValidation("Check the form", mapOf("mood" to "must be 1 to 5"))),
            repository.saveToday(plain),
        )
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `today's check-in and the streak map from the list, and no check-in is null`() = runTest {
        answer(golden("check-ins"))
        answer(
            """
            {"recent":[],"streak":0,"bestStreak":0,"restDaysHeld":0,"restDaysUsed":0,"perfectWeek":true,"week":[]}
            """
        )
        val loaded = repository.checkIns().value()
        val week = listOf(Checked, Rest, Checked, Checked, Upcoming, Upcoming, Upcoming)
        assertEquals(CheckInStreak(days = 6, best = 23, restsHeld = 0, restsUsed = 1, week), loaded.streak)
        val checkIn = requireNotNull(loaded.today)
        assertEquals(LocalDate.of(2026, 9, 24), checkIn.date)
        assertEquals(listOf(4, 3, 2, 4), listOf(checkIn.mood, checkIn.energy, checkIn.stress, checkIn.sleepQuality))
        assertEquals(
            listOf("Long run done.", "Slept badly.", ""),
            listOf(checkIn.wins, checkIn.challenges, checkIn.notes),
        )
        assertEquals(listOf("travel", "race week"), checkIn.tags)
        assertEquals(GOAL_ID to "Run a half marathon", checkIn.relatedGoalId to checkIn.relatedGoalTitle)
        assertEquals("siri", checkIn.source)
        assertEquals(Instant.parse("2026-09-24T07:30:00Z"), checkIn.createdAt)
        assertNull(checkIn.celebration, "a load never celebrates")
        val none = CheckIns(null, streak = CheckInStreak.None.copy(perfectWeek = true))
        assertEquals(Outcome.Ok(none), repository.checkIns())
    }

    @Test
    fun `today is not repeated under Earlier`() = runTest {
        answer(golden("check-ins"))
        assertEquals(
            listOf(LocalDate.of(2026, 9, 23)),
            repository.checkIns().value().earlier.map { it.date },
        )
    }

    @Test
    fun `an earlier day is changed and deleted under its own id`() = runTest {
        val day = Json.parseToJsonElement(golden("check-ins")).jsonObject.getValue("today")
        answer(day.toString())
        server.enqueue(MockResponse.Builder().code(204).build())
        assertEquals(LocalDate.of(2026, 9, 24), repository.update("e5", plain).value().date)
        assertEquals(Outcome.Ok(Unit), repository.delete("e5"))
        val (update, body) = sent()
        assertEquals("PUT" to "/api/v1/check-ins/e5", update.method to update.url.encodedPath)
        assertEquals(JsonPrimitive("android"), body["source"])
        val delete = requireNotNull(server.takeRequest(1, TimeUnit.SECONDS))
        assertEquals("DELETE" to "/api/v1/check-ins/e5", delete.method to delete.url.encodedPath)
    }

    @Test
    fun `a reply maps its kind and text`() = runTest {
        answer("""{"kind":"pattern","text":"Sleep drives it."}""")
        answer("""{"kind":"haiku","text":"Good walk."}""")
        assertEquals(Outcome.Ok(CheckInReply("Sleep drives it.", isPattern = true)), repository.reply())
        assertEquals(Outcome.Ok(CheckInReply("Good walk.", isPattern = false)), repository.reply())
        val request = requireNotNull(server.takeRequest(1, TimeUnit.SECONDS))
        assertEquals("POST" to "/api/v1/check-ins/today/reply", request.method to request.url.encodedPath)
    }

    @Test
    fun `a declined account and a blank note give no reply and no error`() = runTest {
        answer("""{"error":{"message":"Allow AI first","code":"ai_consent_required"}}""", code = 403)
        answer("""{"kind":"daily","text":"   "}""")
        assertEquals(Outcome.Ok(null), repository.reply())
        assertEquals(Outcome.Ok(null), repository.reply())
    }

    @Test
    fun `any other refusal or failure of the reply is an error, asked once`() = runTest {
        answer("""{"error":{"message":"No","code":"plan_required"}}""", code = 403)
        answer("""{"error":{"message":"down"}}""", code = 500)
        assertEquals(Outcome.Err(AppError.Refused("plan_required", "No")), repository.reply())
        assertEquals(Outcome.Err(AppError.Server(500, "down", null)), repository.reply())
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `goals are the active ones, in order`() = runTest {
        answer(
            """{"categories":[],"goals":[""" +
                goal("g1", "Run a half", "active") +
                "," +
                goal("g2", "Old", "achieved") +
                "," +
                goal("g3", "Sleep more", "active") +
                "," +
                goal("g4", "Future", "someday") +
                "]}"
        )
        assertEquals(
            Outcome.Ok(listOf(GoalOption("g1", "Run a half"), GoalOption("g3", "Sleep more"))),
            repository.goals(),
        )
    }

    @Test
    fun `the goals golden maps`() = runTest {
        answer(golden("goals"))
        assertEquals(
            Outcome.Ok(listOf(GoalOption(GOAL_ID, "Run a half marathon"))),
            repository.goals(),
        )
    }

    private fun <T> Outcome<T>.value(): T =
        when (this) {
            is Outcome.Ok -> value
            is Outcome.Err -> error("failed: $error")
        }

    private fun goal(id: String, title: String, status: String) =
        """{"id":"$id","title":"$title","category":"health","status":"$status","milestoneTotal":0,""" +
            """"milestoneDone":0,"createdAt":"2026-09-01T00:00:00Z"}"""
}

private const val GOAL_ID = "b2b2b2b2-b2b2-b2b2-b2b2-b2b2b2b2b2b2"
