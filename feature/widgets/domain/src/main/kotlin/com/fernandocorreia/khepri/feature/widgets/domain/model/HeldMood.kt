package com.fernandocorreia.khepri.feature.widgets.domain.model

import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/**
 * The mood the first tap picked, held for the second (iOS `QuickCheckInStep`). It lapses after ten minutes, and at the
 * account's midnight, so a mood picked for one day is never filed for the next.
 */
data class HeldMood(val mood: Int, val picked: Instant) {
    fun lapses(zone: ZoneId): Instant = minOf(picked + LIFETIME, picked.nextMidnight(zone))

    /** A clock set back leaves one from the future, which is not held either. */
    fun isHeld(now: Instant, zone: ZoneId): Boolean = now >= picked && now < lapses(zone)

    private companion object {
        val LIFETIME: Duration = Duration.ofMinutes(10)
    }
}

/** When the day this falls on in [zone] is over. */
fun Instant.nextMidnight(zone: ZoneId): Instant = atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone).toInstant()

/** Low, okay and good, or drained, OK and full: 2, 3 and 4 on the scale of 1 to 5. */
enum class QuickChoice {
    Low,
    Middle,
    High;

    val value: Int
        get() = ordinal + LOWEST

    private companion object {
        const val LOWEST = 2
    }
}
