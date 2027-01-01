package com.fernandocorreia.khepri.core.notifications.reminders

import java.time.Duration
import java.time.Instant

/**
 * The inexact alarms that the next reminder has used up: how many [times] they came, and when the [first] did. Android
 * gives the next one after the ration an hour after that.
 */
internal data class Woken(val times: Int = 0, val first: Instant? = null)

/** How many inexact alarms Android gives an app, and in what time. */
internal data class Ration(val alarms: Int, val every: Duration = Duration.ofHours(1))

/**
 * How an inexact alarm is made to come in time. Android lets one be late by three quarters of its wait, an hour at most
 * (measured in `docs/spikes/S6-alarms.md`), and a sleeping phone uses all of it. So it is aimed early enough that the
 * latest it may come is the reminder's moment. One that comes early waits again, as long as the system has another to
 * give in time.
 */
internal object Waking {
    /** Close enough to the moment to say so. */
    val CLOSE: Duration = Duration.ofMinutes(1)

    /** As late as an inexact alarm can be, so as early as it is aimed and as a reminder can come. */
    val LATEST: Duration = Duration.ofHours(1)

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
     * Whether to wait again for [reminds]. Once the [ration] is used the next alarm is held back until the first one is
     * long enough ago. Mostly that is just after the reminder's moment, since the first is aimed an hour before it:
     * then those few minutes late, up to [slack], are better than most of an hour early. Whatever the ration, a
     * reminder that no alarm was spent on is waited for, and so is one more than an hour away: after a restart Android
     * may say that the app was never used and gets none.
     */
    fun waits(now: Instant, reminds: Instant, woken: Woken, ration: Ration, slack: Duration): Boolean {
        val left = Duration.between(now, reminds)
        val next = woken.first?.plus(ration.every)
        val isGiven = woken.times < ration.alarms || (next != null && next <= reminds.plus(slack))
        return left > LATEST || left > CLOSE && (woken.times == 0 || isGiven)
    }

    /** How late a reminder that comes [lead] before the start may be: a third of that, and five minutes at most. */
    fun slack(lead: Duration): Duration = lead.dividedBy(THIRD).coerceIn(CLOSE, MOST_SLACK)

    /**
     * The ration in the standby [bucket]. A sleeping phone gives seven whatever the bucket; one is left aside. An app
     * that was never used gets none.
     */
    fun ration(bucket: Int): Ration =
        when {
            bucket <= WORKING_SET -> Ration(PLENTY)
            bucket <= FREQUENT -> Ration(2)
            bucket <= RARE -> Ration(1)
            bucket <= RESTRICTED -> Ration(1, Duration.ofDays(1))
            else -> Ration(0, Duration.ofDays(1))
        }

    private const val THIRD = 3L
    private val MOST_SLACK = Duration.ofMinutes(5)

    /** The `STANDBY_BUCKET_` constants of `UsageStatsManager`. */
    private const val WORKING_SET = 20
    private const val FREQUENT = 30
    private const val RARE = 40
    private const val RESTRICTED = 45
    private const val PLENTY = 6
}
