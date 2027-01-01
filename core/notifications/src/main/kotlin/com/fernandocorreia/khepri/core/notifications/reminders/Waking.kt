package com.fernandocorreia.khepri.core.notifications.reminders

import java.time.Duration

/**
 * How an inexact alarm is made to come in time. Android lets one be late by three quarters of its wait, an hour at most
 * (measured in `docs/spikes/S6-alarms.md`), and a sleeping phone uses all of it. So it is aimed early enough that the
 * latest it may come is the reminder's moment. One that comes early waits again, as long as the system has another to
 * give.
 */
internal object Waking {
    /** Close enough to the moment to say so. */
    val CLOSE: Duration = Duration.ofMinutes(1)
    private val LATEST = Duration.ofHours(1)

    /** A wait of four parts may come three parts late, which makes seven. */
    private const val WAIT = 4L
    private const val LATE = 3L
    private const val WHOLE = WAIT + LATE

    /** How long to wait before the alarm may come, with [left] until the reminder. */
    fun aim(left: Duration): Duration =
        when {
            left.isNegative -> Duration.ZERO
            // From here on three quarters of the wait are more than the hour.
            left > LATEST.multipliedBy(WHOLE).dividedBy(LATE) -> left.minus(LATEST)
            else -> left.multipliedBy(WAIT).dividedBy(WHOLE)
        }

    /**
     * Whether to wait again, with [left] until the reminder and [woken] alarms of the last hour spent on it, out of
     * [ration].
     */
    fun waits(left: Duration, woken: Int, ration: Int): Boolean = left > CLOSE && woken < ration

    /**
     * How many inexact alarms an hour the system gives an app in the standby [bucket]. A sleeping phone gives seven
     * whatever the bucket; one is left aside.
     */
    fun ration(bucket: Int): Int =
        when {
            bucket <= WORKING_SET -> PLENTY
            bucket <= FREQUENT -> 2
            else -> 1
        }

    /** `UsageStatsManager.STANDBY_BUCKET_WORKING_SET` and `STANDBY_BUCKET_FREQUENT`. */
    private const val WORKING_SET = 20
    private const val FREQUENT = 30
    private const val PLENTY = 6
}
