package com.fernandocorreia.khepri.feature.training.data

import com.fernandocorreia.khepri.core.api.endpoint.ExercisesApi
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import com.fernandocorreia.khepri.feature.training.data.repository.RemoteExerciseCatalog
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class ExerciseCatalogTest {
    private val server = MockWebServer()
    private lateinit var catalog: RemoteExerciseCatalog

    @BeforeEach
    fun start() {
        server.start()
        catalog =
            RemoteExerciseCatalog(
                khepriRetrofit(server.url("/").toString(), OkHttpClient()).create(ExercisesApi::class.java)
            )
    }

    @AfterEach fun stop() = server.close()

    @Test
    fun `an exercise is read whole and asked for once`() = runTest {
        answer(200, golden("exercise"))
        val pushUp = (catalog.exercise("push-up") as Outcome.Ok).value
        assertEquals("Push-Up", pushUp.name)
        assertEquals(listOf("triceps", "shoulders"), pushUp.secondaryMuscles)
        assertEquals("strength", pushUp.category)
        assertEquals("beginner", pushUp.difficulty)
        assertEquals("https://youtu.be/IODxDxX7oi4", pushUp.videoUrl)
        assertEquals(512, pushUp.art?.size)
        assertTrue(pushUp.art?.frames.orEmpty().isNotEmpty())
        assertEquals(Outcome.Ok(pushUp), catalog.exercise("push-up"))
        assertEquals(1, server.requestCount)
        assertEquals("/api/v1/exercises/push-up", server.takeRequest().url.encodedPath)
    }

    @Test
    fun `one that failed is asked for again`() = runTest {
        answer(500, "{}")
        assertTrue(catalog.exercise("push-up") is Outcome.Err)
        answer(200, golden("exercise"))
        assertTrue(catalog.exercise("push-up") is Outcome.Ok)
    }

    private fun answer(code: Int, body: String) =
        server.enqueue(
            MockResponse(
                code = code,
                body = body,
                headers = okhttp3.Headers.headersOf("Content-Type", "application/json"),
            )
        )

    private fun golden(name: String): String = checkNotNull(javaClass.getResource("/$name.golden.json")).readText()
}
