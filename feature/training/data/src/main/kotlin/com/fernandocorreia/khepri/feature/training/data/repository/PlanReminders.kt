package com.fernandocorreia.khepri.feature.training.data.repository

import com.fernandocorreia.khepri.core.common.AccountScope
import com.fernandocorreia.khepri.core.common.AccountZone
import com.fernandocorreia.khepri.core.common.PlannedSessions
import com.fernandocorreia.khepri.core.common.ReminderSchedule
import com.fernandocorreia.khepri.core.common.TimedSession
import com.fernandocorreia.khepri.core.common.WorkoutReminders
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.training.data.local.StoredTraining
import com.fernandocorreia.khepri.feature.training.data.remote.toPlan
import com.fernandocorreia.khepri.feature.training.data.remote.toWeek
import com.fernandocorreia.khepri.feature.training.domain.model.Plan
import com.fernandocorreia.khepri.feature.training.domain.model.WEEKDAYS
import com.fernandocorreia.khepri.feature.training.domain.model.Week
import com.fernandocorreia.khepri.feature.training.domain.model.WeekSession
import com.fernandocorreia.khepri.feature.training.domain.repository.TrainingRepository
import java.time.Clock
import java.time.DayOfWeek
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Keeps the phone's reminders in step with what the server last said (iOS `TrainingStore.refreshWeek`). One of them
 * belongs to [TrainingShelf], and nobody waits for it.
 */
internal class PlanReminders
@Inject
constructor(
    private val remote: TrainingRemote,
    private val holder: HeldTraining,
    private val reminders: WorkoutReminders,
    private val account: AccountZone,
    private val clock: Clock,
    @AccountScope private val scope: CoroutineScope,
) {
    private val running = AtomicReference<Job?>()

    /** Next week is read too, so two weeks without the app are covered. A newer call takes this one's place. */
    fun follow(account: String) {
        val job = scope.launch {
            val following = (remote.week(next = true) as? Outcome.Ok)?.value?.toWeek()
            val stored = holder.held.value.stored ?: return@launch
            reminders.follow(account, stored.reminders(following))
        }
        running.getAndSet(job)?.cancel()
    }

    private fun StoredTraining.reminders(following: Week?): ReminderSchedule {
        val weeks = listOfNotNull(week?.toWeek(), following)
        val sessions =
            when {
                plan == null -> emptyList()
                // Nothing said how the weeks are trained: the plan's own days, every week.
                weeks.isEmpty() -> plan.toPlan().timed()
                else -> weeks.flatMap { it.sessions }.mapNotNull { it.timed() }
            }
        return ReminderSchedule(sessions, account.zone ?: clock.zone)
    }
}

/** A week can move sessions off the plan's own days, so these have a date. */
private fun WeekSession.timed(): TimedSession? =
    startTime?.takeUnless { completed }?.let { TimedSession.Dated(focus, it, date) }

private fun Plan.timed(): List<TimedSession> = days.mapIndexedNotNull { index, day ->
    val weekday = weekdayNamed(day.weekday)
    val time = day.startTime
    if (weekday == null || time == null) null
    else TimedSession.Weekly(day.focus, time, weekday, id, index, day.exercises.firstOrNull()?.name)
}

/** The server's English names, read loosely. */
internal fun weekdayNamed(name: String): DayOfWeek? =
    WEEKDAYS.indexOfFirst { it.equals(name.trim(), ignoreCase = true) }.takeIf { it >= 0 }?.let { DayOfWeek.of(it + 1) }

/** For a setting changed outside Training: reading the plan again is what schedules. */
internal class RefreshedSessions @Inject constructor(private val training: TrainingRepository) : PlannedSessions {
    override suspend fun refresh() {
        training.refresh()
    }
}
