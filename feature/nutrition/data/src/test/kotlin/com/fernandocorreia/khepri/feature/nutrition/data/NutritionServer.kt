package com.fernandocorreia.khepri.feature.nutrition.data

import com.fernandocorreia.khepri.core.api.endpoint.CalculatorApi
import com.fernandocorreia.khepri.core.api.endpoint.CaptureApi
import com.fernandocorreia.khepri.core.api.endpoint.NutritionApi
import com.fernandocorreia.khepri.core.api.endpoint.ProgressApi
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import com.fernandocorreia.khepri.feature.nutrition.data.remote.PlateUploadApi
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.OkHttpClient

/** A server answering what the test last gave each call, "GET nutrition/log". */
internal class NutritionServer : Dispatcher(), AutoCloseable {
    data class Call(val key: String, val body: String)

    private val server = MockWebServer().also { it.dispatcher = this }
    private val answers = mutableMapOf<String, MockResponse>()
    private val gates = mutableMapOf<String, CountDownLatch>()
    val calls = CopyOnWriteArrayList<Call>()

    private val retrofit by lazy {
        server.start()
        khepriRetrofit(server.url("/").toString(), OkHttpClient())
    }
    val nutrition: NutritionApi by lazy { retrofit.create(NutritionApi::class.java) }
    val progress: ProgressApi by lazy { retrofit.create(ProgressApi::class.java) }
    val plates: PlateUploadApi by lazy { retrofit.create(PlateUploadApi::class.java) }
    val calculator: CalculatorApi by lazy { retrofit.create(CalculatorApi::class.java) }
    val capture: CaptureApi by lazy { retrofit.create(CaptureApi::class.java) }

    override fun dispatch(request: RecordedRequest): MockResponse {
        val key = "${request.method} ${request.target.removePrefix("/api/v1/")}"
        calls += Call(key, request.body?.utf8().orEmpty())
        // The answer is fixed when the call arrives, as a server reads its data before the network is slow.
        val answer = synchronized(answers) { answers[key] } ?: json(404, """{"error":{"message":"Nothing for $key"}}""")
        gates[key]?.await(WAIT_SECONDS, TimeUnit.SECONDS)
        return answer
    }

    fun answer(call: String, body: String, code: Int = 200) = synchronized(answers) { answers[call] = json(code, body) }

    fun empty(call: String) = synchronized(answers) { answers[call] = MockResponse.Builder().code(204).build() }

    /** Holds [call] until the latch it returns is counted down. */
    fun hold(call: String) = CountDownLatch(1).also { gates[call] = it }

    fun sent(call: String) = calls.filter { it.key == call }.map { it.body }

    override fun close() = server.close()

    private fun json(code: Int, body: String) =
        MockResponse.Builder().code(code).addHeader("Content-Type", "application/json").body(body).build()

    companion object {
        private const val WAIT_SECONDS = 5L

        fun golden(name: String): String =
            requireNotNull(NutritionServer::class.java.getResource("/$name.golden.json")).readText()
    }
}
