package com.fernandocorreia.khepri.feature.crews.data

import com.fernandocorreia.khepri.core.api.endpoint.BlocksApi
import com.fernandocorreia.khepri.core.api.endpoint.CrewsApi
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import com.fernandocorreia.khepri.feature.crews.data.repository.CrewsRepositoryImpl
import com.fernandocorreia.khepri.feature.crews.domain.model.Challenge
import com.fernandocorreia.khepri.feature.crews.domain.model.ChallengeKind
import com.fernandocorreia.khepri.feature.crews.domain.model.Crew
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewBoard
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewMember
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class CrewsRepositoryImplTest {
    private val server = MockWebServer().apply { start() }
    private val retrofit =
        khepriRetrofit(server.url("/").toString(), OkHttpClient.Builder().retryOnConnectionFailure(false).build())
    private val repository =
        CrewsRepositoryImpl(retrofit.create(CrewsApi::class.java), retrofit.create(BlocksApi::class.java))
    private val runners = Crew(CREW, "Morning runners", 2, "https://kheprios.com/i/c/q8w3n5k2ht")

    @AfterEach fun stop() = server.close()

    @Test
    fun `the crews map their golden`() = runTest {
        answer(golden("crews"))
        assertEquals(Outcome.Ok(listOf(runners)), repository.crews())
        assertEquals("GET /api/v1/crews", sent())
    }

    @Test
    fun `a new crew is sent by its name`() = runTest {
        answer(golden("crew"), code = 201)
        assertEquals(Outcome.Ok(runners), repository.create("Morning runners"))
        assertEquals("""POST /api/v1/crews {"name":"Morning runners"}""", sent())
    }

    @Test
    fun `looking behind a link does not join`() = runTest {
        answer(golden("crew"))
        assertEquals(Outcome.Ok(runners), repository.preview("q8w3n5k2ht"))
        assertEquals("GET /api/v1/crews/join/q8w3n5k2ht", sent())
        answer(golden("crew"))
        assertEquals(Outcome.Ok(runners), repository.join("q8w3n5k2ht"))
        assertEquals("POST /api/v1/crews/join/q8w3n5k2ht", sent())
    }

    @Test
    fun `the board maps its golden`() = runTest {
        answer(golden("crew-board"))
        val ana = CrewMember(ANA, "Ana", true, isMe = true, checkedIn = true, workedOut = false, 3, 3)
        val leo = CrewMember(LEO, "Leo", false, isMe = false, checkedIn = false, workedOut = true, 0, 1)
        val board = CrewBoard(runners, listOf(ana, leo), Challenge(ChallengeKind.CheckIns, 5), isOwner = true)
        assertEquals(Outcome.Ok(board), repository.board(CREW))
        assertEquals(ana, board.me)
        assertEquals("GET /api/v1/crews/$CREW", sent())
    }

    @Test
    fun `a kind of challenge from a newer server does not lose the board`() = runTest {
        answer(golden("crew-board").replace("\"checkins\"", "\"steps\""))
        assertNull((repository.board(CREW) as Outcome.Ok).value.challenge)
    }

    @Test
    fun `a challenge is put or taken away`() = runTest {
        answer(golden("crew-board"))
        assertEquals(Outcome.Ok(Unit), repository.setChallenge(CREW, Challenge(ChallengeKind.Workouts, 4)))
        assertEquals("""PUT /api/v1/crews/$CREW/challenge {"kind":"workouts","target":4}""", sent())
        answer(golden("crew-board"))
        repository.setChallenge(CREW, Challenge(ChallengeKind.CheckIns, 1))
        assertEquals("""PUT /api/v1/crews/$CREW/challenge {"kind":"checkins","target":1}""", sent())
        done()
        assertEquals(Outcome.Ok(Unit), repository.setChallenge(CREW, null))
        assertEquals("DELETE /api/v1/crews/$CREW/challenge", sent())
    }

    @Test
    fun `a member is taken out, and blocked`() = runTest {
        done()
        assertEquals(Outcome.Ok(Unit), repository.remove(CREW, LEO))
        assertEquals("DELETE /api/v1/crews/$CREW/members/$LEO", sent())
        done()
        assertEquals(Outcome.Ok(Unit), repository.block(LEO))
        assertEquals("POST /api/v1/blocks/$LEO", sent())
    }

    @Test
    fun `a crew you are not in is not found, and a full one says so in the server's words`() = runTest {
        answer("""{"error":{"code":"not_found","message":"Not found."}}""", code = 404)
        assertEquals(true, (repository.board(CREW) as Outcome.Err).error is AppError.NotFound)
        val full = "This crew is full."
        answer(
            """{"error":{"code":"validation_failed","message":"Check it.","fields":{"crew":"$full"}}}""",
            code = 422,
        )
        val refused = (repository.join("q8w3n5k2ht") as Outcome.Err).error as AppError.FieldValidation
        assertEquals(mapOf("crew" to full), refused.fields)
    }

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(
            MockResponse.Builder().code(code).addHeader("Content-Type", "application/json").body(body).build()
        )

    private fun done() = server.enqueue(MockResponse.Builder().code(204).build())

    /** The next request as `METHOD path body`. */
    private fun sent(): String =
        requireNotNull(server.takeRequest(1, TimeUnit.SECONDS)).let { request ->
            listOf(request.method, request.url.encodedPath, request.body?.utf8().orEmpty()).joinToString(" ").trim()
        }

    /** One of the contract's golden responses. */
    private fun golden(name: String): String =
        requireNotNull(CrewsRepositoryImplTest::class.java.getResource("/$name.golden.json")) { name }.readText()

    private companion object {
        const val CREW = "eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee"
        const val ANA = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"
        const val LEO = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"
    }
}
