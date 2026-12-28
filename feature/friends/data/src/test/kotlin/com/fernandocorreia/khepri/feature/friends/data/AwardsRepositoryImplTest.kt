package com.fernandocorreia.khepri.feature.friends.data

import com.fernandocorreia.khepri.core.api.endpoint.AwardsApi
import com.fernandocorreia.khepri.core.api.endpoint.ProfilesApi
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.friends.data.repository.AwardsRepositoryImpl
import com.fernandocorreia.khepri.feature.friends.domain.model.Award
import com.fernandocorreia.khepri.feature.friends.domain.model.MonthlyChallenge
import com.fernandocorreia.khepri.feature.friends.domain.model.MonthlyMedal
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AwardsRepositoryImplTest {
    private val server = FriendsServer()
    private val repository =
        with(server.retrofit) { AwardsRepositoryImpl(create(AwardsApi::class.java), create(ProfilesApi::class.java)) }
    private val firstWorkout =
        Award(
            id = "workouts_1",
            area = "training",
            name = "First Workout",
            description = "Finish your first workout.",
            target = 1,
            earnedAt = Instant.parse("2026-10-22T09:00:00Z"),
            rarity = "<1%",
        )
    private val september =
        Award(
            id = "monthly-2026-09",
            area = "monthly",
            name = "September 2026 challenge",
            description = "Kept a habit on 12 days in September",
            target = 12,
            earnedAt = Instant.parse("2026-10-21T09:00:00Z"),
            monthly = MonthlyMedal("2026-09", 12),
        )

    @AfterEach fun stop() = server.close()

    @Test
    fun `awards map their golden`() = runTest {
        server.answer(golden("awards"))
        val awards = repository.awards().value()
        assertEquals("GET /api/v1/awards", server.sent())
        assertEquals(listOf(firstWorkout), awards.earned)
        val streak = awards.locked.single()
        assertEquals(12 to 30, streak.progress to streak.target)
        assertNull(streak.earnedAt)
        assertNull(streak.rarity)
        assertNull(awards.challenge)
        assertNull(awards.handle)
    }

    @Test
    fun `the month's medal and challenge come with them`() = runTest {
        server.answer(golden("awards-monthly"))
        val awards = repository.awards().value()
        assertEquals(september, awards.earned.last())
        val october =
            MonthlyChallenge(
                month = "2026-10",
                target = 5,
                progress = 3,
                met = false,
                title = "October challenge",
                goal = "Log 5 workouts in October",
                progressText = "3 of 5 workouts",
            )
        assertEquals(october, awards.challenge)
    }

    @Test
    fun `your handle is there when you have one`() = runTest {
        server.answer("""{"earned":[],"locked":[],"handle":"sam_lifts"}""")
        assertEquals("sam_lifts", repository.awards().value().handle)
        server.answer("""{"earned":[],"locked":[],"handle":""}""")
        assertNull(repository.awards().value().handle)
    }

    @Test
    fun `somebody's whole list, and one they keep to themselves`() = runTest {
        val person = """"displayName":"Ana","handle":"ana_runs","self":false"""
        val badge = """{"id":"pr_1","area":"lifts","name":"PR","description":"d","target":1}"""
        server.answer("""{$person,"shared":true,"earned":[$badge],"locked":[]}""")
        val shared = repository.awardsOf("ana_runs").value()
        assertEquals("GET /api/v1/profiles/ana_runs/awards", server.sent())
        assertEquals("Ana" to listOf("pr_1"), shared.name to shared.earned.map { it.id })
        assertTrue(shared.shared)
        server.answer("""{$person,"shared":false,"earned":[],"locked":[]}""")
        assertFalse(repository.awardsOf("ana_runs").value().shared)
    }

    @Test
    fun `what no device has celebrated, medals too`() = runTest {
        server.answer(golden("unseen"))
        assertEquals(Outcome.Ok(listOf(firstWorkout)), repository.unseen())
        assertEquals("GET /api/v1/awards/unseen", server.sent())
        server.answer(golden("unseen-monthly"))
        assertEquals(september, repository.unseen().value().last())
    }

    @Test
    fun `an award is told as seen, and one not earned is refused`() = runTest {
        server.answer("", code = 204)
        assertEquals(Outcome.Ok(Unit), repository.markSeen("monthly-2026-09"))
        assertEquals("POST /api/v1/awards/monthly-2026-09/seen", server.sent())
        server.answer("""{"error":{"message":"Not found."}}""", code = 404)
        assertEquals(Outcome.Err(AppError.NotFound("Not found.")), repository.markSeen("x"))
    }
}
