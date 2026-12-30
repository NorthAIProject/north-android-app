package com.fernandocorreia.khepri.core.health.read

import com.fernandocorreia.khepri.core.health.HealthKind
import com.fernandocorreia.khepri.core.health.send.ActivityCodes
import com.fernandocorreia.khepri.core.model.DailyAmount
import java.time.Instant
import javax.inject.Inject
import kotlin.math.max

/**
 * Health Connect's own figure for each day, as it gives it. What the sync sends and what the Fitness screen shows both
 * come from here, so they agree on a day with a ride in it.
 */
internal class DayTotals @Inject constructor(private val records: HealthRecords) {
    /**
     * Those of [wanted] that are [granted]; a day without a figure is left out. [HealthTotal.Meters] are those on foot:
     * [exercises], every one that touches the [days], say what was covered otherwise.
     */
    suspend fun read(
        days: Days,
        wanted: Set<HealthTotal>,
        granted: Set<HealthKind>,
        exercises: List<ExerciseRecord>,
    ): Map<HealthTotal, List<DailyAmount>> {
        // Without the workouts nobody can tell what was ridden from what was walked: no distance, not a wrong one.
        val readable =
            wanted.filter { it.kind in granted && (it != HealthTotal.Meters || HealthKind.Exercise in granted) }.toSet()
        if (readable.isEmpty()) return emptyMap()
        val elsewhere =
            exercises.filter { it.type in ActivityCodes.notOnFoot }.map { Stretch(it.start, it.end) }.joined()
        val found = days.each { day, from, to ->
            val figures = records.totals(readable, from, to).toMutableMap()
            figures[HealthTotal.Meters]?.let { all ->
                figures[HealthTotal.Meters] = max(0.0, all - metersOf(elsewhere, from, to))
            }
            figures.map { (total, figure) -> total to DailyAmount(day, figure) }
        }
        return found.flatten().groupBy({ it.first }, { it.second })
    }

    /**
     * What was covered during [stretches], between two instants: a session over midnight gives each day its part. Asked
     * of all apps, as the day's total is, so a ride that two of them recorded is taken off once.
     */
    private suspend fun metersOf(stretches: List<Stretch>, from: Instant, to: Instant): Double =
        stretches
            .filter { it.start < to && it.end > from }
            .sumOf {
                records.totals(setOf(HealthTotal.Meters), maxOf(it.start, from), minOf(it.end, to))[HealthTotal.Meters]
                    ?: 0.0
            }
}
