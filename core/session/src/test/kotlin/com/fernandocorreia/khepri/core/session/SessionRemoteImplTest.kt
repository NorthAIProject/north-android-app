package com.fernandocorreia.khepri.core.session

import com.fernandocorreia.khepri.core.model.AccountProfile
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.di.ApiServices
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class SessionRemoteImplTest {
    private val server = MockWebServer()
    private lateinit var remote: SessionRemoteImpl

    @BeforeEach
    fun start() {
        server.start()
        val client = OkHttpClient.Builder().retryOnConnectionFailure(false).build()
        remote = SessionRemoteImpl(ApiServices(khepriRetrofit(server.url("/").toString(), client)))
    }

    @AfterEach fun stop() = server.close()

    private fun answer(body: String) =
        server.enqueue(MockResponse.Builder().addHeader("Content-Type", "application/json").body(body).build())

    @Test
    fun `me says who the account is and whether it finished onboarding`() = runTest {
        answer(requireNotNull(javaClass.getResource("/me.golden.json")).readText())
        assertEquals(
            Outcome.Ok(
                AccountCheck(
                    onboarded = false,
                    AccountProfile("22222222-2222-2222-2222-222222222222", "Ana"),
                    timezone = "Europe/Lisbon",
                )
            ),
            remote.account(),
        )
    }

    @Test
    fun `an empty display name comes through as empty`() = runTest {
        val id = "33333333-3333-3333-3333-333333333333"
        val user = """"id":"$id","email":"a@example.com","displayName":"","timezone":"UTC","needsOnboarding":false"""
        answer("""{"user":{$user}}""")
        assertEquals(
            Outcome.Ok(AccountCheck(onboarded = true, AccountProfile(id, ""), timezone = "UTC")),
            remote.account(),
        )
    }
}
