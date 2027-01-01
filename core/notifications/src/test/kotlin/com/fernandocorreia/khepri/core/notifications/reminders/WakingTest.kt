package com.fernandocorreia.khepri.core.notifications.reminders

import java.time.Duration
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WakingTest {
    private val waits =
        generateSequence(Duration.ofSeconds(1)) { it.multipliedBy(5).dividedBy(4).plusSeconds(1) }
            .takeWhile { it <= Duration.ofDays(14) }
            .toList()

    /** The latest Android may bring an alarm that is [wait] away: what S6 read from the system. */
    private fun latest(wait: Duration): Duration =
        wait.plus(minOf(wait.multipliedBy(3).dividedBy(4), Duration.ofHours(1)))

    @Test
    fun `as late as it may be, it comes at the reminder's moment and not after`() {
        waits.forEach { left ->
            val behind = left.minus(latest(Waking.aim(left)))
            assertTrue(!behind.isNegative, "late with $left left")
            assertTrue(behind < Duration.ofMillis(10), "$behind early with $left left")
        }
    }

    /** Woken as early as it can be each time: how long before the moment it reminds, and after how many alarms. */
    private fun earliest(from: Duration, ration: Int): Pair<Duration, Int> {
        var left = from
        var woken = 0
        do {
            left -= Waking.aim(left)
            woken++
        } while (Waking.waits(left, woken, ration))
        return left to woken
    }

    @Test
    fun `an app in use is never more than a minute early`() {
        waits.forEach { from ->
            val (early, woken) = earliest(from, Waking.ration(bucket = 20))
            assertTrue(early <= Waking.CLOSE, "$early early from $from")
            assertTrue(woken <= Waking.ration(bucket = 20))
        }
    }

    @Test
    fun `an app hardly used reminds with the last alarm it gets, an hour early at most`() {
        waits.forEach { from ->
            val (early, woken) = earliest(from, Waking.ration(bucket = 40))
            assertEquals(1, woken)
            assertTrue(early <= Duration.ofHours(1))
        }
    }

    @Test
    fun `each bucket has its ration`() {
        assertEquals(listOf(6, 6, 6, 2, 1, 1), listOf(5, 10, 20, 30, 40, 45).map(Waking::ration))
    }

    @Test
    fun `a moment that has passed is not waited for`() {
        assertEquals(Duration.ZERO, Waking.aim(Duration.ofMinutes(-3)))
        assertEquals(false, Waking.waits(Duration.ofMinutes(-3), woken = 0, ration = 6))
    }
}
