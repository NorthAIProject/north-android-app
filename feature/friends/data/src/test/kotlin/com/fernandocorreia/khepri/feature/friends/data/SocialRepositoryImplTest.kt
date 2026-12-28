package com.fernandocorreia.khepri.feature.friends.data

import com.fernandocorreia.khepri.core.api.endpoint.AchievementsApi
import com.fernandocorreia.khepri.core.api.endpoint.BlocksApi
import com.fernandocorreia.khepri.core.api.endpoint.FeedApi
import com.fernandocorreia.khepri.core.api.endpoint.FollowersApi
import com.fernandocorreia.khepri.core.api.endpoint.FollowsApi
import com.fernandocorreia.khepri.core.api.endpoint.InvitesApi
import com.fernandocorreia.khepri.core.api.endpoint.SocialApi
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.friends.data.repository.ConnectionCalls
import com.fernandocorreia.khepri.feature.friends.data.repository.SeenCards
import com.fernandocorreia.khepri.feature.friends.data.repository.SocialRepositoryImpl
import com.fernandocorreia.khepri.feature.friends.domain.model.Award
import com.fernandocorreia.khepri.feature.friends.domain.model.ConnectionChange
import com.fernandocorreia.khepri.feature.friends.domain.model.MonthlyMedal
import com.fernandocorreia.khepri.feature.friends.domain.model.Person
import com.fernandocorreia.khepri.feature.friends.domain.model.Sharing
import com.fernandocorreia.khepri.feature.friends.domain.model.SocialOverview
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SocialRepositoryImplTest {
    private val server = FriendsServer()
    private val cards = SeenCards { FakeSession() }
    private val repository =
        with(server.retrofit) {
            SocialRepositoryImpl(
                create(SocialApi::class.java),
                ConnectionCalls(
                    create(FollowsApi::class.java),
                    create(FollowersApi::class.java),
                    create(BlocksApi::class.java),
                ),
                create(InvitesApi::class.java),
                create(FeedApi::class.java),
                create(AchievementsApi::class.java),
                cards,
            )
        }
    private val ana = Person("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa", "Ana", "ana_runs")

    @AfterEach fun stop() = server.close()

    @Test
    fun `the overview maps its golden`() = runTest {
        server.answer(golden("social"))
        val overview =
            SocialOverview("me_too", "https://kheprios.com/i/k7m2p9qx4r", 2, listOf(ana), listOf(ana), emptyList())
        assertEquals(Outcome.Ok(overview), repository.overview())
        assertEquals("GET /api/v1/social", server.sent())
    }

    @Test
    fun `somebody without a handle has none`() = runTest {
        server.answer(golden("social").replace("ana_runs", ""))
        assertNull(repository.overview().value().followers.single().handle)
    }

    @Test
    fun `the handle is the one the server kept`() = runTest {
        server.answer("""{"handle":"ana_runs"}""")
        assertEquals(Outcome.Ok("ana_runs"), repository.setHandle("@Ana_Runs"))
        assertEquals("""PUT /api/v1/social/handle {"handle":"@Ana_Runs"}""", server.sent())
    }

    @Test
    fun `a handle nobody has is refused in the server's words`() = runTest {
        server.answer("""{"error":{"message":"Nobody has that handle."}}""", code = 404)
        assertEquals(Outcome.Err(AppError.NotFound("Nobody has that handle.")), repository.follow("nobody"))
        assertEquals("""POST /api/v1/follows {"handle":"nobody"}""", server.sent())
    }

    @Test
    fun `each change calls its own address`() = runTest {
        val expected =
            mapOf(
                ConnectionChange.Unfollow to "DELETE /api/v1/follows/a1",
                ConnectionChange.RemoveFollower to "DELETE /api/v1/followers/a1",
                ConnectionChange.Block to "POST /api/v1/blocks/a1",
                ConnectionChange.Unblock to "DELETE /api/v1/blocks/a1",
            )
        assertEquals(ConnectionChange.entries.toSet(), expected.keys)
        expected.forEach { (change, address) ->
            server.answer("", code = 204)
            assertEquals(Outcome.Ok(Unit), repository.change("a1", change))
            assertEquals(address, server.sent())
        }
    }

    @Test
    fun `an invite says whether it connected anybody`() = runTest {
        server.answer("""{"redeemed":true}""")
        assertTrue(repository.redeem("k7m2p9qx4r").value())
        assertEquals("POST /api/v1/invites/k7m2p9qx4r/redeem", server.sent())
        server.answer("""{"redeemed":false}""")
        assertFalse(repository.redeem("k7m2p9qx4r").value())
    }

    @Test
    fun `what the server never sent is left out of a save`() = runTest {
        server.answer("""{"training":true,"streaks":false,"goals":true}""")
        val old = repository.sharing().value()
        assertEquals(Sharing(training = true, streaks = false, goals = true), old)
        server.sent()
        server.answer(golden("sharing"))
        repository.setSharing(old)
        assertEquals(
            """PUT /api/v1/social/sharing {"training":true,"streaks":false,"goals":true}""",
            server.sent(),
        )
    }

    @Test
    fun `what it did send goes back, off too`() = runTest {
        server.answer(golden("sharing"))
        val sharing = repository.sharing().value()
        server.sent()
        server.answer(golden("sharing"))
        repository.setSharing(sharing.copy(xp = false))
        assertEquals(
            """PUT /api/v1/social/sharing {"training":true,"streaks":false,"goals":true,"xp":false,"awards":true}""",
            server.sent(),
        )
    }

    @Test
    fun `the feed maps its golden, and its workout opens from the card`() = runTest {
        server.answer(golden("feed"))
        val (run, weights) = repository.feed().value()
        assertEquals("GET /api/v1/feed", server.sent())
        assertEquals(ana, run.author)
        assertEquals(Triple("Finished Running", "32 min", 3), Triple(run.title, run.detail, run.kudos))
        assertEquals(Instant.parse("2026-10-01T07:30:00Z"), run.at)
        assertTrue(run.kudoed)
        assertFalse(run.isRecap)
        val card = requireNotNull(weights.workout)
        assertEquals(listOf("Squat"), card.recordNames)
        assertEquals(card, cards.find(card.id))
    }

    @Test
    fun `moments of a kind added later, badges and recaps are read`() = runTest {
        listOf("feed-badge", "feed-monthly").forEach {
            server.answer(golden(it))
            assertTrue(repository.feed().value().all { item -> item.title.isNotEmpty() })
        }
        server.answer(golden("feed").replace("\"workout_completed\"", "\"recap_shared\""))
        assertTrue(repository.feed().value().all { it.isRecap })
        server.answer(golden("feed").replace("\"workout_completed\"", "\"moon_landing\""))
        assertEquals(2, repository.feed().value().size)
    }

    @Test
    fun `a badge moment carries every badge of that moment, and a monthly one its medal`() = runTest {
        server.answer(golden("feed-badge"))
        assertEquals(listOf("workouts_1", "pr_1"), repository.feed().value().single().awards.map { it.id })
        server.answer(golden("feed-monthly"))
        val medal =
            Award(
                id = "monthly-2026-09",
                area = "monthly",
                name = "September 2026 challenge",
                description = "Logged 12 workouts in September",
                target = 12,
                earnedAt = Instant.parse("2026-10-01T07:30:00Z"),
                monthly = MonthlyMedal("2026-09", 12),
            )
        assertEquals(listOf(medal), repository.feed().value().single().awards)
        server.answer(golden("feed-badge").replace("\"badge_earned\"", "\"moon_landing\""))
        assertEquals(emptyList<Award>(), repository.feed().value().single().awards)
    }

    @Test
    fun `kudos are given and taken back`() = runTest {
        server.answer("", code = 204)
        assertEquals(Outcome.Ok(Unit), repository.kudos("d1", given = true))
        assertEquals("POST /api/v1/achievements/d1/kudos", server.sent())
        server.answer("", code = 204)
        repository.kudos("d1", given = false)
        assertEquals("DELETE /api/v1/achievements/d1/kudos", server.sent())
    }
}
