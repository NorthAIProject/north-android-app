package com.fernandocorreia.khepri.feature.friends.data

import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import retrofit2.Retrofit

/** A stub of the API that answers in the order it was told to. */
internal class FriendsServer {
    private val server = MockWebServer().apply { start() }

    val retrofit: Retrofit =
        khepriRetrofit(
            server.url("/").toString(),
            OkHttpClient.Builder().retryOnConnectionFailure(false).build(),
        )

    fun answer(body: String, code: Int = 200) =
        server.enqueue(
            MockResponse.Builder().code(code).addHeader("Content-Type", "application/json").body(body).build()
        )

    /** The next request as `METHOD path?query body`. */
    fun sent(): String =
        requireNotNull(server.takeRequest(1, TimeUnit.SECONDS)).let { request ->
            listOf(request.method, path(request.url), request.body?.utf8().orEmpty()).joinToString(" ").trim()
        }

    private fun path(url: HttpUrl) = url.encodedPath + url.encodedQuery?.let { "?$it" }.orEmpty()

    fun close() = server.close()
}

internal fun <T> Outcome<T>.value(): T = (this as Outcome.Ok).value

/** One of the contract's golden responses. */
internal fun golden(name: String): String =
    requireNotNull(FriendsServer::class.java.getResource("/$name.golden.json")) { name }.readText()

internal class FakeSession(id: String? = "u1") : SignedInState {
    override val account = MutableStateFlow(id)
}
