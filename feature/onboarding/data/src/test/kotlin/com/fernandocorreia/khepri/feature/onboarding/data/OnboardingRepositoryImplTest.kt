package com.fernandocorreia.khepri.feature.onboarding.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.fernandocorreia.khepri.core.api.endpoint.OnboardingApi
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import com.fernandocorreia.khepri.feature.onboarding.data.local.WizardDraftStore
import com.fernandocorreia.khepri.feature.onboarding.data.repository.OnboardingRepositoryImpl
import com.fernandocorreia.khepri.feature.onboarding.domain.model.CoachingStyle
import com.fernandocorreia.khepri.feature.onboarding.domain.model.FocusArea
import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardDraft
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class OnboardingRepositoryImplTest {
    @TempDir lateinit var dir: File
    private val server = MockWebServer()
    private lateinit var api: OnboardingApi

    @BeforeEach
    fun start() {
        server.start()
        val client = OkHttpClient.Builder().retryOnConnectionFailure(false).build()
        api = khepriRetrofit(server.url("/").toString(), client).create(OnboardingApi::class.java)
    }

    @AfterEach fun stop() = server.close()

    private fun TestScope.repository() =
        OnboardingRepositoryImpl(
            api,
            WizardDraftStore(
                PreferenceDataStoreFactory.create(scope = backgroundScope) { File(dir, "d.preferences_pb") },
                { OnboardingGatewayFake() },
            ),
        )

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(
            MockResponse.Builder().code(code).addHeader("Content-Type", "application/json").body(body).build()
        )

    private fun golden(name: String): String =
        requireNotNull(javaClass.getResource("/$name.golden.json")) { name }.readText()

    private fun sentBody(): String {
        val request = requireNotNull(server.takeRequest(1, TimeUnit.SECONDS))
        assertEquals("POST", request.method)
        assertEquals("/api/v1/onboarding", request.url.encodedPath)
        return request.body?.utf8().orEmpty()
    }

    @Test
    fun `a preset style sends only the preset`() = runTest {
        answer(golden("onboarding"))
        val draft =
            WizardDraft(
                focusAreas = listOf(FocusArea.Fitness),
                coachingStyle = CoachingStyle.Direct,
                goal = " Run a half marathon ",
            )
        assertEquals(Outcome.Ok(Unit), repository().submit(draft))
        assertEquals(
            """{"focusAreas":["fitness"],"coachingStyle":"direct","nearTermGoal":"Run a half marathon"}""",
            sentBody(),
        )
    }

    @Test
    fun `areas go in the order they were picked, and a custom style sends its words, trimmed`() = runTest {
        answer(golden("onboarding"))
        val draft =
            WizardDraft(
                focusAreas = listOf(FocusArea.Personal, FocusArea.Health),
                coachingStyle = CoachingStyle.Custom,
                customStyle = "  blunt, but ask first ",
                goal = "Sleep more",
            )
        repository().submit(draft)
        assertEquals(
            """{"focusAreas":["personal","health"],"coachingStyle":"custom",""" +
                """"coachingStyleCustom":"blunt, but ask first","nearTermGoal":"Sleep more"}""",
            sentBody(),
        )
    }

    @Test
    fun `custom words are not sent unless Custom was chosen`() = runTest {
        answer(golden("onboarding"))
        repository().submit(WizardDraft(focusAreas = listOf(FocusArea.Work), customStyle = "left over", goal = "Ship"))
        assertEquals("""{"focusAreas":["work"],"coachingStyle":"custom","nearTermGoal":"Ship"}""", sentBody())
    }

    @Test
    fun `a refused field comes back by the server's key`() = runTest {
        answer(
            """{"error":{"message":"Check the fields.","fields":{"focus_areas":"Pick at least one focus area."}}}""",
            code = 422,
        )
        assertEquals(
            Outcome.Err(
                AppError.FieldValidation("Check the fields.", mapOf("focus_areas" to "Pick at least one focus area."))
            ),
            repository().submit(WizardDraft()),
        )
    }
}
