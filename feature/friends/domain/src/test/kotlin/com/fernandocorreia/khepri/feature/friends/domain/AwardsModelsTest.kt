package com.fernandocorreia.khepri.feature.friends.domain

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.friends.domain.model.Award
import com.fernandocorreia.khepri.feature.friends.domain.model.Awards
import com.fernandocorreia.khepri.feature.friends.domain.model.AwardsLink
import com.fernandocorreia.khepri.feature.friends.domain.model.MonthlyChallenge
import com.fernandocorreia.khepri.feature.friends.domain.model.MonthlyMedal
import com.fernandocorreia.khepri.feature.friends.domain.model.Profile
import com.fernandocorreia.khepri.feature.friends.domain.model.SharedAwards
import com.fernandocorreia.khepri.feature.friends.domain.model.SharedWorkouts
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadAwards
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** iOS `AwardsModelTests`, and the awards of `ProfileScreenModelTests`. */
class AwardsModelsTest {
    private val firstWorkout = badge("workouts_1", earnedAt = "2026-10-22T09:00:00Z")
    private val streak = badge("streak_30").copy(progress = 12, target = 30)
    private val medal =
        badge("monthly-2026-10", earnedAt = "2026-10-23T09:00:00Z").copy(monthly = MonthlyMedal("2026-10", 5))

    private fun awards(earned: List<Award> = emptyList(), locked: List<Award> = emptyList()) =
        Awards(earned, locked, challenge = null, handle = null)

    @Test
    fun `a badge still to earn says how far along it is`() {
        assertFalse(streak.isEarned)
        assertEquals(0.4f, streak.fraction)
    }

    @Test
    fun `an earned badge has no progress`() {
        assertTrue(firstWorkout.isEarned)
        assertEquals(0f, firstWorkout.copy(progress = 1).fraction)
    }

    @Test
    fun `progress never leaves the bar`() {
        assertEquals(1f, streak.copy(progress = 50).fraction)
        assertEquals(0f, streak.copy(progress = -1).fraction)
        assertEquals(0f, streak.copy(target = 0).fraction)
    }

    @Test
    fun `earned come newest first, and the rest nearest first`() {
        val older = badge("a", earnedAt = "2026-01-01T00:00:00Z")
        val newer = badge("b", earnedAt = "2026-06-01T00:00:00Z")
        val near = badge("near").copy(progress = 9, target = 10)
        val shown = awards(earned = listOf(older, newer), locked = listOf(streak, near))
        assertEquals(listOf("b", "a"), shown.newest.map { it.id })
        assertEquals(listOf("near", "streak_30"), shown.nearest.map { it.id })
    }

    @Test
    fun `a monthly medal is listed but not counted, nor among the latest badges`() {
        val shown = awards(earned = listOf(firstWorkout, medal), locked = listOf(streak))
        assertEquals(listOf(medal, firstWorkout), shown.newest)
        assertEquals(1 to 2, shown.badgesEarned to shown.badges)
        assertEquals(listOf(firstWorkout), shown.latestBadges)
    }

    @Test
    fun `the latest are three badges`() {
        val earned = (1..5).map { badge("b$it", earnedAt = "2026-10-0${it}T00:00:00Z") }
        assertEquals(listOf("b5", "b4", "b3"), awards(earned = earned).latestBadges.map { it.id })
    }

    @Test
    fun `a challenge fills its bar and no more`() {
        val challenge =
            MonthlyChallenge(
                "2026-10",
                target = 5,
                progress = 3,
                met = false,
                title = "t",
                goal = "g",
                progressText = "p",
            )
        assertEquals(0.6f, challenge.fraction)
        assertEquals(1f, challenge.copy(progress = 4, target = 0).fraction)
        assertEquals(1f, challenge.copy(progress = 9).fraction)
    }

    @Test
    fun `what no device has celebrated is new`() = runTest {
        val server = FakeAwards(awards(earned = listOf(firstWorkout, medal)), unseen = listOf(medal))
        val page = (LoadAwards(server)() as Outcome.Ok).value
        assertTrue(page.isNew(medal))
        assertFalse(page.isNew(firstWorkout))
    }

    @Test
    fun `not knowing what is new still shows the awards`() = runTest {
        val server = FakeAwards(awards(earned = listOf(firstWorkout)), unseen = listOf(firstWorkout))
        server.unseenRefusal = AppError.Network(interrupted = false)
        val page = (LoadAwards(server)() as Outcome.Ok).value
        assertEquals(listOf(firstWorkout), page.awards.earned)
        assertFalse(page.isNew(firstWorkout))
    }

    @Test
    fun `awards that did not load are not held up by what is new`() = runTest {
        val refusal = AppError.Network(interrupted = false)
        val server = FakeAwards(awards())
        server.awardsRefusal = refusal
        server.unseenGate = CompletableDeferred()
        assertEquals(Outcome.Err(refusal), LoadAwards(server)())
    }

    @Test
    fun `your own profile leads to the awards screen, with none yet too`() {
        assertEquals(AwardsLink.Mine, profile(isSelf = true, SharedAwards.Held(listOf(firstWorkout))).awardsLink)
        assertEquals(AwardsLink.Mine, profile(isSelf = true, SharedAwards.None).awardsLink)
        assertNull(profile(isSelf = true, SharedAwards.Hidden).awardsLink)
    }

    @Test
    fun `somebody else's leads to their list, when there is one`() {
        assertEquals(AwardsLink.Theirs, profile(isSelf = false, SharedAwards.Held(listOf(medal))).awardsLink)
        assertNull(profile(isSelf = false, SharedAwards.None).awardsLink)
        assertNull(profile(isSelf = false, SharedAwards.Hidden).awardsLink)
    }

    private fun profile(isSelf: Boolean, awards: SharedAwards) =
        Profile(
            id = "a",
            name = "Ana",
            handle = "ana_runs",
            followers = 0,
            following = 0,
            isSelf = isSelf,
            isFollowing = false,
            level = null,
            workoutCount = null,
            workouts = SharedWorkouts.Hidden,
            awards = awards,
            challenge = null,
        )
}

internal fun badge(id: String, earnedAt: String? = null) =
    Award(
        id,
        area = "training",
        name = id,
        description = "Because.",
        earnedAt = earnedAt?.let(Instant::parse),
        target = 1,
    )
