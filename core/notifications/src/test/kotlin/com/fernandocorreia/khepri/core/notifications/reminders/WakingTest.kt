package com.fernandocorreia.khepri.core.notifications.reminders

import java.time.Duration
import java.time.Instant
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

    private val reminds = Instant.parse("2026-10-07T17:45:00Z")
    private val slack = Duration.ofMinutes(5)

    /**
     * When it reminds, counted from its moment: with [from] to go, [ration] alarms, and a phone that brings each one
     * [delay] after it may, unless that is later than it must. An alarm over the ration is held back, and then comes.
     */
    private fun told(from: Duration, ration: Ration, delay: Duration): Duration {
        val came = mutableListOf<Instant>()
        var now = reminds.minus(from)
        do {
            val wait = Waking.aim(Duration.between(now, reminds))
            val asked = now.plus(minOf(wait.plus(delay), latest(wait)))
            val held = came.getOrNull(came.size - ration.alarms)?.plus(ration.every)
            now = maxOf(asked, held ?: asked)
            came += now
        } while (Waking.waits(now, reminds, Woken(came.size, came.first()), ration, slack))
        return Duration.between(reminds, now)
    }

    @Test
    fun `an app in use is never more than a minute early, and not late`() {
        val delays = listOf(Duration.ZERO, Duration.ofMinutes(5), Duration.ofMinutes(20), Duration.ofHours(1))
        waits.forEach { from ->
            delays.forEach { delay ->
                val told = told(from, Waking.ration(bucket = 20), delay)
                assertTrue(told >= Waking.CLOSE.negated() && told <= Duration.ZERO, "$told from $from, $delay late")
            }
        }
    }

    @Test
    fun `an app hardly used, with over two hours to go, is at most five minutes late, awake or asleep`() {
        listOf(30, 40).map(Waking::ration).forEach { ration ->
            waits
                .filter { it >= Duration.ofMinutes(140) }
                .forEach { from ->
                    // Asleep, each alarm comes at the last moment it may; awake, a few minutes after the first.
                    val asleep = told(from, ration, Duration.ofDays(1))
                    assertTrue(asleep.abs() < Duration.ofSeconds(1), "$asleep from $from, asleep with $ration")
                    val awake = told(from, ration, Duration.ofMinutes(4))
                    assertTrue(awake >= Waking.CLOSE.negated() && awake <= slack, "$awake from $from with $ration")
                }
        }
    }

    @Test
    fun `with the last alarm gone half an hour before, it reminds at once`() {
        val now = reminds.minus(Duration.ofMinutes(30))
        assertEquals(false, Waking.waits(now, reminds, Woken(1, now), Ration(1), slack))
        assertEquals(true, Waking.waits(now, reminds, Woken(1, now), Ration(2), slack))
        // One a day, or none at all: an hour before is no better.
        val early = reminds.minus(Duration.ofMinutes(59))
        assertEquals(true, Waking.waits(early, reminds, Woken(1, early), Waking.ration(bucket = 40), slack))
        listOf(45, 50).map(Waking::ration).forEach {
            assertEquals(false, Waking.waits(early, reminds, Woken(1, early), it, slack))
        }
    }

    @Test
    fun `whatever the ration, it is never told before an alarm came, nor more than an hour early`() {
        listOf(5, 10, 20, 30, 40, 45, 50).map(Waking::ration).forEach { ration ->
            waits
                .filter { it > Waking.CLOSE }
                .forEach { from ->
                    val now = reminds.minus(from)
                    assertTrue(Waking.waits(now, reminds, Woken(), ration, slack), "$from to go, $ration, none spent")
                    val spent = Woken(9, now.minus(Duration.ofMinutes(1)))
                    if (from > Duration.ofHours(1)) {
                        assertTrue(Waking.waits(now, reminds, spent, ration, slack), "$from to go, $ration, all spent")
                    }
                }
        }
    }

    @Test
    fun `each bucket has its ration`() {
        assertEquals(listOf(6, 6, 6, 2, 1, 1, 0), listOf(5, 10, 20, 30, 40, 45, 50).map { Waking.ration(it).alarms })
    }

    @Test
    fun `late by a third of the lead, one minute at least and five at most`() {
        val leads = listOf(0L, 5, 10, 15, 30, 60)
        assertEquals(
            listOf(60L, 100, 200, 300, 300, 300),
            leads.map { Waking.slack(Duration.ofMinutes(it)).seconds },
        )
    }

    @Test
    fun `a moment that has passed is not waited for`() {
        assertEquals(Duration.ZERO, Waking.aim(Duration.ofMinutes(-3)))
        assertEquals(false, Waking.waits(reminds.plusSeconds(180), reminds, Woken(), Ration(6), slack))
    }
}
