package com.fernandocorreia.khepri.feature.friends.data

import com.fernandocorreia.khepri.core.api.endpoint.LeaderboardApi
import com.fernandocorreia.khepri.core.api.endpoint.ProfilesApi
import com.fernandocorreia.khepri.core.api.endpoint.XpApi
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.friends.data.repository.LeaderboardRepositoryImpl
import com.fernandocorreia.khepri.feature.friends.data.repository.ProfileRepositoryImpl
import com.fernandocorreia.khepri.feature.friends.data.repository.SeenCards
import com.fernandocorreia.khepri.feature.friends.domain.model.Board
import com.fernandocorreia.khepri.feature.friends.domain.model.BoardEntry
import com.fernandocorreia.khepri.feature.friends.domain.model.CardExercise
import com.fernandocorreia.khepri.feature.friends.domain.model.Leaderboard
import com.fernandocorreia.khepri.feature.friends.domain.model.Level
import com.fernandocorreia.khepri.feature.friends.domain.model.Person
import com.fernandocorreia.khepri.feature.friends.domain.model.SharedAwards
import com.fernandocorreia.khepri.feature.friends.domain.model.SharedWorkouts
import com.fernandocorreia.khepri.feature.friends.domain.model.XpEarned
import com.fernandocorreia.khepri.feature.friends.domain.model.XpSummary
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The profile cases are iOS `ProfileScreenModelTests`. */
class PeopleRepositoriesTest {
    private val server = FriendsServer()
    private val session = FakeSession()
    private val cards = SeenCards { session }
    private val profiles = ProfileRepositoryImpl(server.retrofit.create(ProfilesApi::class.java), cards)
    private val boards =
        LeaderboardRepositoryImpl(
            server.retrofit.create(LeaderboardApi::class.java),
            server.retrofit.create(XpApi::class.java),
        )
    private val pushDay = "11111111-1111-1111-1111-111111111111"

    @AfterEach fun stop() = server.close()

    @Test
    fun `each board asks for its metric, and only XP for a period`() = runTest {
        val expected =
            mapOf(
                Board.XpWeek to "GET /api/v1/leaderboard?metric=xp&period=week",
                Board.XpAll to "GET /api/v1/leaderboard?metric=xp&period=all",
                Board.Streak to "GET /api/v1/leaderboard?metric=streak",
                Board.Workouts to "GET /api/v1/leaderboard?metric=workouts",
            )
        assertEquals(Board.entries.toSet(), expected.keys)
        expected.forEach { (board, address) ->
            server.answer("""{"metric":"xp","sharing":true,"entries":[]}""")
            assertEquals(Outcome.Ok(Leaderboard(emptyList(), sharing = true)), boards.board(board))
            assertEquals(address, server.sent())
        }
    }

    @Test
    fun `a board's rows say who, how much and the level when it is shared`() = runTest {
        server.answer(
            """{"metric":"xp","period":"week","sharing":false,"entries":[
            {"rank":1,"userId":"a","displayName":"Ana","handle":"ana_runs","value":210,"me":false,
             "level":{"number":3,"title":"Regular","floor":300,"next":800}},
            {"rank":2,"userId":"b","displayName":"Bo","handle":"","value":0,"me":true}]}"""
        )
        val rows =
            listOf(
                BoardEntry(1, Person("a", "Ana", "ana_runs"), me = false, value = 210, levelTitle = "Regular"),
                BoardEntry(2, Person("b", "Bo", null), me = true, value = 0, levelTitle = null),
            )
        assertEquals(Outcome.Ok(Leaderboard(rows, sharing = false)), boards.board(Board.XpWeek))
    }

    @Test
    fun `the summary reads what was earned, not the list it replaced`() = runTest {
        server.answer(
            """{"total":6200,"weekTotal":40,"level":{"number":9,"title":"Legend","floor":6000},
            "week":[{"kind":"workout","count":1,"points":20}],
            "earned":[{"kind":"form_check","count":2,"points":40}]}"""
        )
        val summary = XpSummary(6200, Level(9, "Legend", 6000, null), 40, listOf(XpEarned("form_check", 2, 40)))
        assertEquals(Outcome.Ok(summary), boards.summary())
        assertEquals("GET /api/v1/xp", server.sent())
    }

    @Test
    fun `a shared profile lists its workouts`() = runTest {
        server.answer(golden("profiles-profile"))
        val profile = profiles.profile("ana_runs").value()
        assertEquals("GET /api/v1/profiles/ana_runs", server.sent())
        val recent = profile.workouts as SharedWorkouts.Recent
        assertEquals(listOf("Push day", "Push day"), recent.cards.map { it.name })
        assertEquals(CardExercise("Bench press", 4, 1600.0, "100 kg × 5", isRecord = true), recent.cards[0].top[0])
        assertEquals(14, profile.workoutCount)
        assertEquals(Level(3, "Regular", 300, 800), profile.level)
        assertEquals(12 to 9, profile.followers to profile.following)
        assertTrue(profile.isFollowing)
        assertFalse(profile.isSelf)
        assertEquals(recent.cards[0], profiles.seen(pushDay))
    }

    @Test
    fun `a private profile says hidden and shows no numbers`() = runTest {
        server.answer(golden("profiles-profile-private"))
        val profile = profiles.profile("ana_runs").value()
        assertEquals(SharedWorkouts.Hidden, profile.workouts)
        assertNull(profile.workoutCount)
        assertNull(profile.level)
    }

    @Test
    fun `shared with nothing yet is not hidden, and no shares at all is`() = runTest {
        val shared = golden("profiles-profile-private").replace("\"training\": false", "\"training\": true")
        server.answer(shared)
        assertEquals(SharedWorkouts.None, profiles.profile("ana_runs").value().workouts)
        server.answer(shared.replace("\"shares\"", "\"later\""))
        assertEquals(SharedWorkouts.Hidden, profiles.profile("ana_runs").value().workouts)
    }

    @Test
    fun `shared awards list newest first, with the month's challenge`() = runTest {
        server.answer(golden("profiles-profile-monthly"))
        val profile = profiles.profile("ana_runs").value()
        val held = profile.awards as SharedAwards.Held
        assertEquals(listOf("monthly-2026-09", "workouts_1"), held.newest.map { it.id })
        assertEquals("October challenge", profile.challenge?.title)
    }

    @Test
    fun `awards shared with none yet are not hidden, and kept private or never mentioned they are`() = runTest {
        val shared = golden("profiles-profile-monthly").replace("\"awards\": [", "\"later\": [")
        val kept = shared.replace("\"awards\": true", "\"awards\": false")
        val before = shared.replace("\"awards\": true", "\"later\": true")
        val answers = mapOf(shared to SharedAwards.None, kept to SharedAwards.Hidden, before to SharedAwards.Hidden)
        assertEquals(3, answers.size)
        answers.forEach { (body, awards) ->
            server.answer(body)
            assertEquals(awards, profiles.profile("ana_runs").value().awards)
        }
    }

    @Test
    fun `a challenge follows the awards switch, but your own always shows`() = runTest {
        val kept = golden("profiles-profile-monthly").replace("\"awards\": true", "\"awards\": false")
        server.answer(kept)
        assertNull(profiles.profile("ana_runs").value().challenge)
        server.answer(kept.replace("\"self\": false", "\"self\": true"))
        assertEquals("October challenge", profiles.profile("ana_runs").value().challenge?.title)
    }

    @Test
    fun `somebody not followed, and yourself`() = runTest {
        val stranger = golden("profiles-profile").replace("\"following\": \"accepted\"", "\"following\": \"\"")
        server.answer(stranger)
        assertFalse(profiles.profile("ana_runs").value().isFollowing)
        server.answer(stranger.replace("\"self\": false", "\"self\": true"))
        assertTrue(profiles.profile("ana_runs").value().isSelf)
    }

    @Test
    fun `the next page is asked for from the time the server gave, to the millisecond`() = runTest {
        server.answer(
            golden("profiles-profile-workouts")
                .replace("\"before\": \"2026-10-18T18:30:00Z\"", "\"before\": \"2026-10-18T18:30:00.123456Z\"")
        )
        val page = profiles.workouts("ana_runs").value()
        assertEquals("GET /api/v1/profiles/ana_runs/workouts", server.sent())
        assertEquals(Instant.parse("2026-10-18T18:30:00.123456Z"), page.before)
        server.answer(golden("profiles-profile-workouts-private"))
        val last = profiles.workouts("ana_runs", page.before).value()
        assertEquals("GET /api/v1/profiles/ana_runs/workouts?before=2026-10-18T18%3A30%3A00.123Z", server.sent())
        assertFalse(last.shared)
        assertNull(last.before)
    }

    @Test
    fun `cards are forgotten at sign-out, and an answer that lands after it is not kept`() = runTest {
        server.answer(golden("profiles-profile-workouts"))
        profiles.workouts("ana_runs")
        val card = requireNotNull(profiles.seen(pushDay))
        session.account.value = null
        cards.afterLogout(SignOutReason.Explicit)
        assertNull(profiles.seen(pushDay))
        cards.keep("u1", listOf(card))
        session.account.value = "u2"
        cards.keep("u1", listOf(card))
        assertNull(profiles.seen(pushDay))
    }
}
