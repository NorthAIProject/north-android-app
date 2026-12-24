package com.fernandocorreia.khepri.feature.wellbeing.data

import com.fernandocorreia.khepri.core.network.khepriRetrofit
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import retrofit2.Retrofit

/** A server that answers what it is told, for the repositories' tests. */
internal class StubServer : AutoCloseable {
    private val server = MockWebServer().also { it.start() }
    val retrofit: Retrofit = khepriRetrofit(server.url("/").toString(), OkHttpClient())
    val requests: Int
        get() = server.requestCount

    fun golden(name: String): String =
        requireNotNull(javaClass.getResource("/$name.golden.json")) { "no golden $name" }.readText()

    fun answer(body: String, code: Int = 200) =
        server.enqueue(
            MockResponse.Builder().code(code).addHeader("Content-Type", "application/json").body(body).build()
        )

    fun answerNothing(code: Int) = server.enqueue(MockResponse.Builder().code(code).build())

    /** The next request as "METHOD path body". */
    fun sent(): String {
        val request = server.takeRequest()
        return "${request.method} ${request.target.removePrefix("/api/v1/")} ${request.body?.utf8().orEmpty()}".trim()
    }

    override fun close() = server.close()
}
