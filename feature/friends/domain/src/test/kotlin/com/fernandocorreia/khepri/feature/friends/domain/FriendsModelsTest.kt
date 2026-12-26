package com.fernandocorreia.khepri.feature.friends.domain

import com.fernandocorreia.khepri.feature.friends.domain.model.Board
import com.fernandocorreia.khepri.feature.friends.domain.model.CardExercise
import com.fernandocorreia.khepri.feature.friends.domain.model.Level
import com.fernandocorreia.khepri.feature.friends.domain.model.SharedThing
import com.fernandocorreia.khepri.feature.friends.domain.model.Sharing
import com.fernandocorreia.khepri.feature.friends.domain.model.WorkoutCard
import java.time.Instant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** iOS `LeaderboardTests` and the parts of `WorkoutCardFormatTests` that are not wording. */
class FriendsModelsTest {
    private val regular = Level(3, "Regular", floor = 300, next = 800)

    @Test
    fun `progress is how far into the level, inside the bar`() {
        assertEquals(0.08f, regular.progress(340))
        assertEquals(0f, regular.progress(300))
        assertEquals(0.5f, regular.progress(550))
        assertEquals(1f, regular.progress(900))
        assertEquals(0f, regular.progress(100))
        assertEquals(460 to 0, regular.missing(340) to regular.missing(900))
    }

    @Test
    fun `the top level has no progress`() {
        assertNull(Level(9, "Legend", floor = 6000, next = null).progress(6200))
        assertNull(Level(1, "New", floor = 0, next = 0).progress(10))
        assertNull(Level(9, "Legend", floor = 6000, next = null).missing(6200))
    }

    @Test
    fun `turning on a board flips only its switch`() {
        val none = Sharing(training = false, streaks = false, goals = false, xp = false, awards = false)
        val on = Board.entries.associateWith { none.with(it.needs, shared = true) }
        assertEquals(none.copy(xp = true), on[Board.XpWeek])
        assertEquals(none.copy(xp = true), on[Board.XpAll])
        assertEquals(none.copy(streaks = true), on[Board.Streak])
        assertEquals(none.copy(training = true), on[Board.Workouts])
    }

    @Test
    fun `every switch reads back what it was set to`() {
        val none = Sharing(training = false, streaks = false, goals = false)
        SharedThing.entries.forEach { assertEquals(true, none.with(it, shared = true)[it]) }
        assertNull(none[SharedThing.Xp])
        assertNull(none[SharedThing.Awards])
    }

    private fun exercise(name: String, isRecord: Boolean = false) = CardExercise(name, 3, 900.0, null, isRecord)

    private fun card(records: Int, vararg exercises: CardExercise, seconds: Int = 3600) =
        WorkoutCard("s1", "Push day", Instant.EPOCH, seconds, 9, 3200.5, null, records, exercises.toList())

    @Test
    fun `a card names its two biggest exercises, and a record on any of them`() {
        val card = card(2, exercise("Bench", isRecord = true), exercise("Press"), exercise("Squat", isRecord = true))
        assertEquals(listOf("Bench", "Press"), card.top.map { it.name })
        assertEquals(listOf("Bench", "Squat"), card.recordNames)
        assertEquals(0, card.unnamedRecords)
    }

    @Test
    fun `records beyond the named exercises are counted, not lost`() {
        assertEquals(2, card(3, exercise("Bench", isRecord = true), exercise("Press")).unnamedRecords)
        assertEquals(0, card(0).unnamedRecords)
    }

    @Test
    fun `under half a minute rounds to none`() {
        assertEquals(listOf(60, 0, 1), listOf(3600, 20, 30).map { card(0, seconds = it).minutes })
    }
}
