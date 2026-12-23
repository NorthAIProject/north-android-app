package com.fernandocorreia.khepri.feature.settings.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.AccountApi
import com.fernandocorreia.khepri.core.api.endpoint.SettingsApi
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import com.fernandocorreia.khepri.feature.settings.domain.appearance.AppearanceSetting
import com.fernandocorreia.khepri.feature.settings.domain.model.AccountSettings
import com.fernandocorreia.khepri.feature.settings.domain.model.AiCurrent
import com.fernandocorreia.khepri.feature.settings.domain.model.AiKey
import com.fernandocorreia.khepri.feature.settings.domain.model.AiProvider
import com.fernandocorreia.khepri.feature.settings.domain.model.CoachingTone
import com.fernandocorreia.khepri.feature.settings.domain.model.Diet
import com.fernandocorreia.khepri.feature.settings.domain.model.Preferences
import com.fernandocorreia.khepri.feature.settings.domain.model.Profile
import com.fernandocorreia.khepri.feature.settings.domain.model.StatsDigestCadence
import com.fernandocorreia.khepri.feature.settings.domain.model.UnitsSystem
import com.fernandocorreia.khepri.feature.settings.domain.repository.UNKNOWN_VALUE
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
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class SettingsRepositoryImplTest {
    private val server = MockWebServer()
    private lateinit var repository: SettingsRepositoryImpl
    private lateinit var account: AccountSettingsRepositoryImpl
    private lateinit var ai: AiProviderRepositoryImpl

    @BeforeEach
    fun start() {
        server.start()
        val client = OkHttpClient.Builder().retryOnConnectionFailure(false).build()
        val retrofit = khepriRetrofit(server.url("/").toString(), client)
        repository =
            SettingsRepositoryImpl(retrofit.create(SettingsApi::class.java), retrofit.create(AccountApi::class.java))
        account = AccountSettingsRepositoryImpl(retrofit.create(SettingsApi::class.java))
        ai = AiProviderRepositoryImpl(retrofit.create(SettingsApi::class.java))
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
        val text = request.body?.utf8().orEmpty()
        return request to if (text.isEmpty()) JsonObject(emptyMap()) else Json.parseToJsonElement(text).jsonObject
    }

    private val ana =
        Profile(
            "ana@example.com",
            "Ana",
            "Europe/Lisbon",
            "en",
            "Be direct. Skip pep talks. Challenge me.",
            CoachingTone.Direct,
        )

    @Test
    fun `the profile reads every field the pages show`() = runTest {
        answer(golden("profile"))
        assertEquals(Outcome.Ok(ana), repository.profile())
        assertEquals("/api/v1/settings/profile", sent().first.url.encodedPath)
    }

    @Test
    fun `a profile save sends every field but the appearance, so another device's choice stays`() = runTest {
        answer(golden("profile"))
        repository.saveProfile(ana.copy(displayName = "Ana M", coachingTone = CoachingTone.ToughLove))
        val (request, body) = sent()
        assertEquals("PUT", request.method)
        assertEquals(setOf("email", "displayName", "timezone", "locale", "coachingStyle", "coachingTone"), body.keys)
        assertEquals(JsonPrimitive("tough_love"), body["coachingTone"])
        assertEquals(JsonPrimitive("Ana M"), body["displayName"])
    }

    @Test
    fun `the account's settings are its language and appearance, null until it chose one`() = runTest {
        answer(golden("profile-appearance"))
        assertEquals(Outcome.Ok(AccountSettings("en", AppearanceSetting.Light)), account.accountSettings())
        answer(golden("profile"))
        assertEquals(Outcome.Ok(AccountSettings("en", appearance = null)), account.accountSettings())
    }

    @Test
    fun `an appearance save sends the server's own profile back with only the appearance changed`() = runTest {
        answer(golden("profile"))
        answer(golden("profile-appearance"))
        assertEquals(Outcome.Ok(Unit), account.saveAppearance(AppearanceSetting.Dark))
        assertEquals("GET", sent().first.method)
        val (request, body) = sent()
        assertEquals("PUT", request.method)
        val stored = Json.parseToJsonElement(golden("profile")).jsonObject
        assertEquals(stored + ("appearance" to JsonPrimitive("dark")), body.toMap())
    }

    @Test
    fun `an appearance save writes nothing over a profile it cannot read or send back whole`() = runTest {
        answer("{}", code = 500)
        assertEquals(
            AppError.Server::class,
            (account.saveAppearance(AppearanceSetting.Dark) as Outcome.Err).error::class,
        )
        answer(golden("profile").replace("\"direct\"", "\"stoic\""))
        val refused = (account.saveAppearance(AppearanceSetting.Dark) as Outcome.Err).error
        assertEquals(UNKNOWN_VALUE, (refused as AppError.FieldValidation).fields["coachingTone"])
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `a tone this build does not know reads as unknown, and the profile still loads`() = runTest {
        answer(golden("profile").replace("\"direct\"", "\"stoic\""))
        assertEquals(Outcome.Ok(ana.copy(coachingTone = CoachingTone.Unknown)), repository.profile())
    }

    @Test
    fun `notifications round-trip every field, the newer two included`() = runTest {
        answer(golden("notifications"))
        val settings = (repository.notifications() as Outcome.Ok).value
        assertEquals(StatsDigestCadence.Weekly, settings.statsDigestCadence)
        assertEquals("22:00", settings.quietStart)
        assertEquals(false, settings.coachCheckIns)
        sent()
        answer(golden("notifications"))
        repository.saveNotifications(settings.copy(eveningHour = 20))
        val (request, body) = sent()
        assertEquals("PUT", request.method)
        assertEquals(Json.parseToJsonElement(golden("notifications")).jsonObject.keys, body.keys)
        assertEquals(JsonPrimitive(20), body["eveningHour"])
    }

    @Test
    fun `notifications from a server without the coach switches send them back left out`() = runTest {
        val older =
            Json.parseToJsonElement(golden("notifications")).jsonObject.filterKeys {
                it != "coachCheckIns" && it != "coachAdjustsTraining"
            }
        answer(JsonObject(older).toString())
        val settings = (repository.notifications() as Outcome.Ok).value
        assertNull(settings.coachCheckIns)
        sent()
        answer(JsonObject(older).toString())
        repository.saveNotifications(settings)
        val body = sent().second
        assertEquals(false, "coachCheckIns" in body || "coachAdjustsTraining" in body)
    }

    @Test
    fun `units read and save with the defaults sent back as they came`() = runTest {
        answer("""{"unitsSystem":"metric","defaultGoal":"general","defaultMacroSplit":"balanced"}""")
        val preferences = (repository.preferences() as Outcome.Ok).value
        assertEquals(UnitsSystem.Metric, preferences.units)
        sent()
        answer("""{"unitsSystem":"imperial","defaultGoal":"general","defaultMacroSplit":"balanced"}""")
        repository.savePreferences(preferences.copy(units = UnitsSystem.Imperial))
        val body = sent().second
        assertEquals(JsonPrimitive("imperial"), body["unitsSystem"])
        assertEquals(JsonPrimitive("general"), body["defaultGoal"])
        assertEquals(JsonPrimitive("balanced"), body["defaultMacroSplit"])
    }

    @Test
    fun `diets save as the exact selected ids`() = runTest {
        answer(golden("diets"))
        val diets = (repository.diets() as Outcome.Ok).value
        assertEquals(
            Diet("12121212-1212-1212-1212-121212121212", "Vegetarian", "No meat or fish.", selected = true),
            diets.first(),
        )
        sent()
        answer(golden("diets"))
        repository.saveDiets(emptyList())
        val (request, body) = sent()
        assertEquals("/api/v1/settings/diets", request.url.encodedPath)
        assertEquals(JsonObject(mapOf("dietIds" to JsonArray(emptyList()))), body)
    }

    @Test
    fun `delete account posts the typed email and takes a 204`() = runTest {
        server.enqueue(MockResponse.Builder().code(204).build())
        assertEquals(Outcome.Ok(Unit), repository.deleteAccount("ana@example.com"))
        val (request, body) = sent()
        assertEquals("POST", request.method)
        assertEquals("/api/v1/account/delete", request.url.encodedPath)
        assertEquals(JsonObject(mapOf("confirmEmail" to JsonPrimitive("ana@example.com"))), body)
    }

    @Test
    fun `units and a digest cadence this build does not know read as unknown`() = runTest {
        answer("""{"unitsSystem":"furlongs","defaultGoal":"general","defaultMacroSplit":"balanced"}""")
        assertEquals(UnitsSystem.Unknown, (repository.preferences() as Outcome.Ok).value.units)
        answer(golden("notifications").replace("\"weekly\"", "\"hourly\""))
        assertEquals(
            StatsDigestCadence.Unknown,
            (repository.notifications() as Outcome.Ok).value.statsDigestCadence,
        )
    }

    @Test
    fun `a card holding an unknown value saves nothing and names the field`() = runTest {
        fun refused(field: String) = Outcome.Err(AppError.FieldValidation(UNKNOWN_VALUE, mapOf(field to UNKNOWN_VALUE)))
        assertEquals(refused("coachingTone"), repository.saveProfile(ana.copy(coachingTone = CoachingTone.Unknown)))
        assertEquals(
            refused("unitsSystem"),
            repository.savePreferences(Preferences(UnitsSystem.Unknown, "general", "balanced")),
        )
        answer(golden("notifications"))
        val settings = (repository.notifications() as Outcome.Ok).value
        sent()
        assertEquals(
            refused("statsDigestCadence"),
            repository.saveNotifications(settings.copy(statsDigestCadence = StatsDigestCadence.Unknown)),
        )
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `a rejected profile field maps to FieldValidation and is not retried`() = runTest {
        answer("""{"error":{"message":"Check the form","fields":{"timezone":"unknown zone"}}}""", code = 422)
        assertEquals(
            Outcome.Err(AppError.FieldValidation("Check the form", mapOf("timezone" to "unknown zone"))),
            repository.saveProfile(ana),
        )
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `AI settings read the providers and the key in use, never the key itself`() = runTest {
        answer(golden("ai-settings"))
        val settings = (ai.aiSettings() as Outcome.Ok).value
        assertEquals("/api/v1/settings/ai", sent().first.url.encodedPath)
        assertEquals(
            AiProvider(
                name = "openrouter",
                label = "OpenRouter",
                baseUrl = "https://openrouter.ai/api/v1",
                defaultModel = "openai/gpt-4o-mini",
                keyHint = "sk-or-…",
                note = "Hundreds of models behind one key.",
            ),
            settings.providers[0],
        )
        assertEquals(AiProvider(name = "hermes", label = "Hermes", requiresBaseUrl = true), settings.providers[1])
        assertEquals(AiCurrent("openrouter", "…9f2c", "openai/gpt-4o-mini", supportsTools = true), settings.current)
        assertEquals("OpenRouter", settings.label("openrouter"))
    }

    @Test
    fun `saving a key sends blank model and base URL absent`() = runTest {
        answer(golden("ai-settings"))
        ai.saveAiKey(AiKey("openrouter", "key-under-test", "", ""))
        val (request, body) = sent()
        assertEquals("PUT", request.method)
        assertEquals(setOf("provider", "apiKey"), body.keys)
        assertEquals(JsonPrimitive("key-under-test"), body["apiKey"])
        answer(golden("ai-settings"))
        ai.saveAiKey(AiKey("hermes", "key-under-test", "my-model", "https://gateway.example.com/v1"))
        assertEquals(setOf("provider", "apiKey", "model", "baseUrl"), sent().second.keys)
    }

    @Test
    fun `going back to Khepri's providers takes a 204, and a key never prints`() = runTest {
        server.enqueue(MockResponse.Builder().code(204).build())
        assertEquals(Outcome.Ok(Unit), ai.removeAiKey())
        assertEquals("DELETE", sent().first.method)
        assertFalse(AiKey("openrouter", "key-under-test", "", "").toString().contains("key-under-test"))
    }
}
