package com.fernandocorreia.khepri.feature.today.data

import com.fernandocorreia.khepri.core.api.endpoint.DailyPostsApi
import com.fernandocorreia.khepri.core.api.endpoint.NudgesApi
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import com.fernandocorreia.khepri.feature.today.data.repository.DailyPostRepositoryImpl
import com.fernandocorreia.khepri.feature.today.data.repository.NudgeRepositoryImpl
import com.fernandocorreia.khepri.feature.today.domain.model.DailyPost
import com.fernandocorreia.khepri.feature.today.domain.model.DailyPosts
import com.fernandocorreia.khepri.feature.today.domain.model.Nudge
import com.fernandocorreia.khepri.feature.today.domain.model.Nudges
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NudgesAndPostsTest {
    private val server = MockWebServer().also { it.start() }
    private val retrofit = khepriRetrofit(server.url("/").toString(), OkHttpClient())
    private val nudges = NudgeRepositoryImpl(retrofit.create(NudgesApi::class.java))
    private val posts = DailyPostRepositoryImpl(retrofit.create(DailyPostsApi::class.java))
    private val missed =
        Nudge(
            "77777777-aaaa-aaaa-aaaa-777777777777",
            "No check-in for three days",
            "Thirty seconds keeps the thread.",
            "/app/check-ins",
            unread = true,
            Instant.parse("2026-09-24T18:00:00Z"),
        )

    @AfterEach fun stop() = server.close()

    private fun golden(name: String) =
        requireNotNull(javaClass.getResource("/$name.golden.json")) { "no golden $name" }.readText()

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(
            MockResponse.Builder().code(code).addHeader("Content-Type", "application/json").body(body).build()
        )

    private fun sent(): String = server.takeRequest().run { "$method ${target.removePrefix("/api/v1/")}" }

    @Test
    fun `the bell lists what is open and counts the unread`() = runBlocking {
        answer(golden("nudges"))
        assertEquals(Outcome.Ok(Nudges(listOf(missed), unread = 1)), nudges.nudges())
        assertEquals("GET nudges", sent())
    }

    @Test
    fun `opening from the bell sends no from`() = runBlocking {
        val one =
            """{"id":"${missed.id}","kind":"a kind of tomorrow","title":"${missed.title}","body":"${missed.body}",
            "href":"/app/check-ins","unread":false,"createdAt":"2026-09-24T18:00:00Z"}"""
        repeat(3) { answer(one) }
        assertEquals(Outcome.Ok(missed.copy(unread = false)), nudges.open(missed.id))
        assertEquals(Outcome.Ok(Unit), nudges.read(missed.id))
        assertEquals(Outcome.Ok(Unit), nudges.dismiss(missed.id))
        assertEquals("POST nudges/${missed.id}/open", sent())
        assertEquals("POST nudges/${missed.id}/read", sent())
        assertEquals("POST nudges/${missed.id}/dismiss", sent())
    }

    @Test
    fun `one dismissed elsewhere is not found`() = runBlocking {
        answer("""{"error":{"message":"That notification is gone."}}""", code = 404)
        val answer = nudges.open(missed.id)
        assertTrue(answer is Outcome.Err && answer.error is AppError.NotFound, "$answer")
    }

    @Test
    fun `the posts come with their calendar day`() = runBlocking {
        answer(golden("daily-posts"))
        val today =
            DailyPost(
                "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa",
                LocalDate.of(2026, 10, 20),
                "Water before meals",
                "First paragraph.\n\nSecond paragraph.",
                aiGenerated = true,
                kudos = 3,
                kudoed = true,
            )
        val yesterday =
            DailyPost(
                "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb",
                LocalDate.of(2026, 10, 19),
                "A steadier bedtime",
                "One paragraph.",
                aiGenerated = true,
                kudos = 0,
                kudoed = false,
            )
        assertEquals(Outcome.Ok(DailyPosts(today, listOf(yesterday))), posts.posts())
        assertEquals("GET daily-posts", sent())
    }

    @Test
    fun `no post today reads as none`() = runBlocking {
        answer(golden("daily-posts-empty"))
        assertEquals(Outcome.Ok(DailyPosts(null, emptyList())), posts.posts())
    }

    @Test
    fun `giving is a POST and taking back a DELETE`() = runBlocking {
        repeat(2) { server.enqueue(MockResponse.Builder().code(204).build()) }
        assertEquals(Outcome.Ok(Unit), posts.kudos("p1", given = true))
        assertEquals(Outcome.Ok(Unit), posts.kudos("p1", given = false))
        assertEquals("POST daily-posts/p1/kudos", sent())
        assertEquals("DELETE daily-posts/p1/kudos", sent())
    }
}
