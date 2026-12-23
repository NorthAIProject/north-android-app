package com.fernandocorreia.khepri.core.common.review

import com.fernandocorreia.khepri.core.common.SignOutReason
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** iOS `ReviewPrompterTests`, all 16, with the clock moved by hand. */
class ReviewPrompterTest {
    private class HandClock(var now: Instant = Instant.ofEpochSecond(1_800_000_000)) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId): Clock = this

        override fun instant(): Instant = now

        fun advance(days: Long) {
            now += Duration.ofDays(days)
        }
    }

    private class MemoryStore(initial: ReviewRecord = ReviewRecord()) : ReviewStore {
        val stored = MutableStateFlow(initial)
        override val record = stored

        override suspend fun update(change: (ReviewRecord) -> ReviewRecord): ReviewRecord {
            stored.value = change(stored.value)
            return stored.value
        }
    }

    private val clock = HandClock()
    private val store = MemoryStore()

    private fun prompter(on: ReviewStore = store) = ReviewPrompter(on, clock, CoroutineScope(Dispatchers.Unconfined))

    private suspend fun ReviewPrompter.succeed(days: Int) =
        repeat(days) {
            clock.advance(1)
            recordSuccess()
        }

    private val ReviewPrompter.due: Boolean
        get() = promptDue.value

    @Test
    fun `prompts after the third day with a success`() = runTest {
        val prompter = prompter()
        prompter.succeed(2)
        assertFalse(prompter.due)
        prompter.succeed(1)
        assertEquals(3, store.stored.value.successCount)
        assertTrue(prompter.due)
    }

    @Test
    fun `counts at most once a day`() = runTest {
        val prompter = prompter()
        clock.advance(1)
        repeat(5) {
            prompter.recordSuccess()
            clock.now += Duration.ofMinutes(1)
        }
        assertEquals(1, store.stored.value.successCount)
        assertFalse(prompter.due)
    }

    @Test
    fun `never prompts in the first day`() = runTest {
        val earlier = MemoryStore(ReviewRecord(successCount = 3))
        val prompter = prompter(earlier)
        clock.now += Duration.ofHours(23)
        prompter.recordSuccess()
        assertFalse(prompter.shouldPrompt())
        clock.now += Duration.ofHours(2)
        assertTrue(prompter.shouldPrompt())
    }

    @Test
    fun `waits 120 days between prompts`() = runTest {
        val prompter = prompter()
        prompter.succeed(3)
        prompter.didPrompt()
        prompter.succeed(3)
        assertFalse(prompter.due)
        clock.advance(110)
        prompter.recordSuccess()
        assertFalse(prompter.due, "113 days since the prompt")
        clock.advance(10)
        prompter.recordSuccess()
        assertTrue(prompter.due)
    }

    @Test
    fun `turned off never prompts, and stays off for the next prompter`() = runTest {
        val prompter = prompter()
        prompter.setEnabled(false)
        prompter.succeed(5)
        assertFalse(prompter.due)
        assertFalse(prompter().enabled.first())
    }

    @Test fun `on by default`() = runTest { assertTrue(prompter().enabled.first()) }

    @Test
    fun `prompting resets the count and records the time`() = runTest {
        val prompter = prompter()
        prompter.succeed(3)
        prompter.didPrompt()
        assertEquals(0, store.stored.value.successCount)
        assertFalse(prompter.due)
        assertEquals(clock.now, store.stored.value.lastPromptAt)
    }

    @Test
    fun `skipping waits for the next success`() = runTest {
        val prompter = prompter()
        prompter.succeed(3)
        prompter.skipPrompt()
        assertFalse(prompter.due)
        assertEquals(3, store.stored.value.successCount)
        clock.now += Duration.ofMinutes(1)
        prompter.recordSuccess()
        assertTrue(prompter.due)
    }

    @Test
    fun `a milestone asks on the first day`() = runTest {
        val prompter = prompter()
        clock.now += Duration.ofMinutes(1)
        prompter.recordMilestone()
        assertTrue(prompter.due)
        assertTrue(prompter.shouldPrompt(), "the presenter's check must not veto a milestone")
        assertEquals(0, store.stored.value.successCount)
    }

    @Test
    fun `a milestone survives a success before the ask`() = runTest {
        val prompter = prompter()
        prompter.recordSuccess()
        prompter.recordMilestone(once = "firstWorkout")
        prompter.recordSuccess()
        assertTrue(prompter.due)
        assertTrue(prompter.shouldPrompt())
    }

    @Test
    fun `a once milestone asks only once, remembered across launches, each key its own`() = runTest {
        val prompter = prompter()
        prompter.recordMilestone(once = "firstWorkout")
        assertTrue(prompter.due)
        prompter.skipPrompt()
        prompter.recordMilestone(once = "firstWorkout")
        assertFalse(prompter.due)
        assertFalse(prompter.shouldPrompt())

        val relaunched = prompter()
        relaunched.recordMilestone(once = "firstWorkout")
        assertFalse(relaunched.due)
        prompter.recordMilestone(once = "firstAward")
        assertTrue(prompter.due)
    }

    @Test
    fun `a milestone waits out the cooldown`() = runTest {
        val prompter = prompter()
        prompter.recordMilestone()
        prompter.didPrompt()
        clock.advance(119)
        prompter.recordMilestone()
        assertFalse(prompter.due)
        assertFalse(prompter.shouldPrompt())
        clock.advance(2)
        prompter.recordMilestone()
        assertTrue(prompter.due)
    }

    @Test
    fun `a milestone in the cooldown still uses up its once`() = runTest {
        val prompter = prompter()
        prompter.recordMilestone()
        prompter.didPrompt()
        prompter.recordMilestone(once = "firstWorkout")
        clock.advance(121)
        prompter.recordMilestone(once = "firstWorkout")
        assertFalse(prompter.due)
    }

    @Test
    fun `turned off blocks a milestone`() = runTest {
        val prompter = prompter()
        prompter.setEnabled(false)
        prompter.recordMilestone(once = "firstWorkout")
        assertFalse(prompter.due)
        assertFalse(prompter.shouldPrompt())
    }

    @Test
    fun `asking clears the milestone`() = runTest {
        val prompter = prompter()
        prompter.recordMilestone()
        prompter.didPrompt()
        assertFalse(prompter.due)
        assertFalse(prompter.shouldPrompt())
    }

    @Test
    fun `skipping lets the milestone go`() = runTest {
        val prompter = prompter()
        prompter.recordMilestone()
        prompter.skipPrompt()
        assertFalse(prompter.shouldPrompt())
        prompter.recordSuccess()
        assertFalse(prompter.due, "one success on day one is not enough on its own")
    }

    @Test
    fun `an unwritable store never asks`() = runTest {
        val broken =
            object : ReviewStore {
                override val record = MutableStateFlow(ReviewRecord(enabled = false))

                override suspend fun update(change: (ReviewRecord) -> ReviewRecord): ReviewRecord? = null
            }
        val prompter = prompter(broken)
        prompter.succeed(5)
        prompter.recordMilestone()
        assertFalse(prompter.due)
        assertFalse(prompter.shouldPrompt())
    }

    @Test
    fun `sign-out lets a due prompt go and keeps the device's record`() = runTest {
        val prompter = prompter()
        prompter.succeed(3)
        prompter.recordMilestone()
        prompter.afterLogout(SignOutReason.Explicit)
        assertFalse(prompter.due)
        assertEquals(3, store.stored.value.successCount)
    }
}
