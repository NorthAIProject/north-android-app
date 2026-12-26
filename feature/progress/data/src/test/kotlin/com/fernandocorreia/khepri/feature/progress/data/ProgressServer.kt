package com.fernandocorreia.khepri.feature.progress.data

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import java.util.concurrent.TimeUnit
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import retrofit2.Retrofit

/** A stub of the API that answers in the order it was told to. */
internal class ProgressServer {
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

    /** The next request's path and query, as sent. */
    fun asked(): String =
        requireNotNull(server.takeRequest(1, TimeUnit.SECONDS)).url.let { url ->
            url.encodedPath + url.encodedQuery?.let { "?$it" }.orEmpty()
        }

    /** The next request as `METHOD path body`. */
    fun sent(): String =
        requireNotNull(server.takeRequest(1, TimeUnit.SECONDS)).let { request ->
            listOf(request.method, request.url.encodedPath, request.body?.utf8().orEmpty()).joinToString(" ").trim()
        }

    fun close() = server.close()
}

internal fun <T> Outcome<T>.value(): T = (this as Outcome.Ok).value
