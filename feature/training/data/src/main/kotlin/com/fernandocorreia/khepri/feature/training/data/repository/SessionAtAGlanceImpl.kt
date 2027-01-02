package com.fernandocorreia.khepri.feature.training.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.ActivityApi
import com.fernandocorreia.khepri.core.api.endpoint.LiftsApi
import com.fernandocorreia.khepri.core.api.model.ActivitySessionDto
import com.fernandocorreia.khepri.core.common.AccountClock
import com.fernandocorreia.khepri.core.common.GlanceSession
import com.fernandocorreia.khepri.core.common.SessionAtAGlance
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.training.domain.model.PlanDay
import com.fernandocorreia.khepri.feature.training.domain.repository.TrainingRepository
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** The plan's half of iOS `Glance.load`. */
internal class SessionAtAGlanceImpl
@Inject
constructor(
    private val training: TrainingRepository,
    private val activities: ActivityApi,
    private val lifts: LiftsApi,
    @AccountClock private val clock: Clock,
) : SessionAtAGlance {
    override suspend fun read(): Outcome<GlanceSession?> =
        when (val answer = training.refresh()) {
            is Outcome.Err -> answer
            is Outcome.Ok -> Outcome.Ok(training.observe().first()?.value?.plan?.days?.atAGlance())
        }

    private suspend fun List<PlanDay>.atAGlance(): GlanceSession? {
        val today = LocalDate.now(clock)
        fun PlanDay.isToday() = weekdayNamed(weekday) == today.dayOfWeek
        val done = firstOrNull { it.completedThisWeek && it.isToday() }
        return if (done != null) GlanceSession.Done(done.focus, lengthOf(done.weekday, today))
        else
            firstOrNull { it.isNext }
                ?.let { GlanceSession.Planned(it.focus, weekdayNamed(it.weekday), it.startTime, it.isToday()) }
    }

    /** The list of sessions does not say which plan day one finished; its recap does. */
    private suspend fun lengthOf(weekday: String, today: LocalDate): Duration? {
        val recent = (apiCall(map = { it.recent }) { activities.getActivity() } as? Outcome.Ok)?.value.orEmpty()
        return recent
            .filter { it.status == ActivitySessionDto.Status.COMPLETED && it.endedOn() == today }
            .sortedByDescending { it.endedAt }
            .firstNotNullOfOrNull { session ->
                (apiCall(map = { it }) { lifts.getWorkoutRecap(session.id) } as? Outcome.Ok)
                    ?.value
                    ?.takeIf { it.planWeekday.equals(weekday, ignoreCase = true) }
                    ?.let { Duration.ofSeconds(it.durationSeconds.toLong()) }
            }
    }

    private fun ActivitySessionDto.endedOn(): LocalDate? = endedAt?.atZone(clock.zone)?.toLocalDate()
}
