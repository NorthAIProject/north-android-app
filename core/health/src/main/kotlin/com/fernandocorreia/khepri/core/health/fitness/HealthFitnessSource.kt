package com.fernandocorreia.khepri.core.health.fitness

import com.fernandocorreia.khepri.core.common.FitnessSource
import com.fernandocorreia.khepri.core.common.FitnessSpan
import com.fernandocorreia.khepri.core.common.HEALTH_UNREADABLE
import com.fernandocorreia.khepri.core.common.HealthAvailability
import com.fernandocorreia.khepri.core.health.HealthKind
import com.fernandocorreia.khepri.core.health.read.DayTotals
import com.fernandocorreia.khepri.core.health.read.Days
import com.fernandocorreia.khepri.core.health.read.ExerciseRecord
import com.fernandocorreia.khepri.core.health.read.HealthRecords
import com.fernandocorreia.khepri.core.health.read.HealthSeries
import com.fernandocorreia.khepri.core.health.read.HealthTotal
import com.fernandocorreia.khepri.core.health.read.answered
import com.fernandocorreia.khepri.core.health.read.reading
import com.fernandocorreia.khepri.core.health.sync.InFront
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DailyAmount
import com.fernandocorreia.khepri.core.model.FitnessSnapshot
import com.fernandocorreia.khepri.core.model.FitnessWorkout
import com.fernandocorreia.khepri.core.model.Outcome
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import javax.inject.Inject

/** iOS `HealthKitFitnessSource`: reads Health Connect for the screen, whether or not it syncs. Keeps nothing. */
internal class HealthFitnessSource
@Inject
constructor(
    private val records: HealthRecords,
    private val dayTotals: DayTotals,
    private val inFront: InFront,
    private val clock: Clock,
) : FitnessSource {
    override val isAvailable: Boolean
        get() = records.availability == HealthAvailability.Available

    override suspend fun read(today: LocalDate, span: FitnessSpan): Outcome<FitnessSnapshot> = reading {
        // Read from the background it may be empty without a word, which is not the same as nothing recorded.
        val snapshot =
            if (inFront.now()) answered { snapshot(today, records.granted(), span == FitnessSpan.Week) } else null
        if (snapshot != null && inFront.now()) Outcome.Ok(snapshot)
        else Outcome.Err(AppError.Refused(HEALTH_UNREADABLE, message = null))
    }

    private suspend fun snapshot(today: LocalDate, granted: Set<HealthKind>, isWeek: Boolean): FitnessSnapshot {
        val sessions = Days(today.minusDays(if (isWeek) WEEK_DAYS else WORKOUT_DAYS), today, clock.zone)
        val exercises =
            if (HealthKind.Exercise in granted)
                records.exercises(sessions.start, sessions.end).filter { it.end > it.start }
            else emptyList()
        val daily =
            dayTotals.read(
                Days(today.minusDays((if (isWeek) WEEK_DAYS else DAILY_DAYS) - 1), today, clock.zone),
                setOf(HealthTotal.Steps, HealthTotal.Meters),
                granted,
                exercises,
            )
        return FitnessSnapshot(
            steps = daily[HealthTotal.Steps].withValue(),
            distanceKm = daily[HealthTotal.Meters].withValue().map { it.copy(value = it.value / METERS_PER_KM) },
            workouts =
                exercises
                    .sortedByDescending { it.start }
                    .map { it.workout(readsMeters = !isWeek && HealthKind.Distance in granted) },
            vo2Max = if (!isWeek && HealthKind.Vo2Max in granted) vo2Max(today) else emptyList(),
        )
    }

    private suspend fun ExerciseRecord.workout(readsMeters: Boolean): FitnessWorkout {
        val meters =
            if (readsMeters) {
                records.totals(setOf(HealthTotal.Meters), start, end, app)[HealthTotal.Meters]
            } else null
        return FitnessWorkout(id, workoutKind(type), start, Duration.between(start, end), meters?.takeIf { it > 0 })
    }

    private suspend fun vo2Max(today: LocalDate): List<DailyAmount> {
        val days = Days(today.minusDays(VO2_MAX_DAYS), today, clock.zone)
        return records
            .series(HealthSeries.Vo2Max, days.start, days.end)
            .groupBy { days.dayOf(it.at) }
            .toSortedMap()
            .map { (day, readings) -> DailyAmount(day, readings.map { it.value }.average()) }
    }

    private fun List<DailyAmount>?.withValue(): List<DailyAmount> = orEmpty().filter { it.value > 0 }

    private companion object {
        /** Whole days with today. A week never begins earlier. */
        const val DAILY_DAYS = 14L
        const val WEEK_DAYS = 7L
        const val WORKOUT_DAYS = 30L
        const val VO2_MAX_DAYS = 90L
        const val METERS_PER_KM = 1000.0
    }
}
