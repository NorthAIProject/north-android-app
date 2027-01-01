package com.fernandocorreia.khepri.core.notifications.reminders

import com.fernandocorreia.khepri.core.common.ReminderChoice
import com.fernandocorreia.khepri.core.common.ReminderSchedule
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.common.WorkoutReminders
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Keeps one alarm set for the next reminder, always from what is stored, and tells it when it comes. One change runs at
 * a time, so the alarm left at the end is the newest schedule's.
 */
@Singleton
internal class PhoneReminders
@Inject
constructor(
    private val store: ReminderStore,
    private val alarms: ReminderAlarms,
    private val notice: ReminderNotice,
    private val clock: Clock,
) : WorkoutReminders, SignOutCleaner {
    private val turn = Mutex()

    override val choice: Flow<ReminderChoice> = store.choice

    override suspend fun choose(choice: ReminderChoice): Unit = turn.withLock {
        store.choose(choice)
        // What the new lead would have told already is not told now.
        store.followed()?.let { store.dealtWith(maxOf(it.dealtWith, clock.instant())) }
        settle(Woken())
    }

    override suspend fun follow(account: String, schedule: ReminderSchedule): Unit = turn.withLock {
        store.follow(account, schedule, clock.instant())
        settle(Woken())
    }

    override suspend fun settle(): Unit = woke(Woken())

    /** An alarm came, and [woken] is what the next reminder has used up with it. */
    suspend fun woke(woken: Woken): Unit = turn.withLock {
        settle(if (woken.times > 0 && woken.first == null) woken.copy(first = clock.instant()) else woken)
    }

    /** Whatever the reason: the next person on this phone is not told of somebody else's workouts. */
    override suspend fun afterLogout(reason: SignOutReason): Unit = turn.withLock {
        store.forget()
        alarms.cancel()
        notice.clear()
    }

    private suspend fun settle(woken: Woken) {
        val followed = store.followed()
        val choice = store.choice.first()
        if (followed == null || !choice.enabled) alarms.cancel()
        else tell(followed, Duration.ofMinutes(choice.leadMinutes.toLong()), woken)
    }

    /** Tells all that is due, and sets the alarm for what comes after. */
    private suspend fun tell(followed: Followed, lead: Duration, woken: Woken) {
        var now = clock.instant()
        var next = followed.schedule.next(followed.dealtWith, now, lead)
        var spent = woken
        while (next.isNotEmpty() && isTime(now, next.first().reminds, lead, spent)) {
            next.forEach { notice.show(it, now) }
            // Counted here too: on a disk that takes no writes the store would give the same one for ever.
            val dealtWith = next.first().reminds
            store.dealtWith(dealtWith)
            spent = Woken()
            now = clock.instant()
            next = followed.schedule.next(dealtWith, now, lead)
        }
        if (next.isEmpty()) alarms.cancel() else alarms.set(now, next.first().reminds, spent)
    }

    private fun isTime(now: Instant, reminds: Instant, lead: Duration, woken: Woken): Boolean =
        if (alarms.isExact) now >= reminds else !Waking.waits(now, reminds, woken, alarms.ration, Waking.slack(lead))
}
