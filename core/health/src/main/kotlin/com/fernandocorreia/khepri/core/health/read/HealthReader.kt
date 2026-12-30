package com.fernandocorreia.khepri.core.health.read

import com.fernandocorreia.khepri.core.health.HealthKind
import com.fernandocorreia.khepri.core.health.send.ActivityCodes
import com.fernandocorreia.khepri.core.model.DailyAmount
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlin.math.max
import kotlin.math.roundToLong

/**
 * iOS `HealthKitSource`: reads the days from one to today, by the phone's midnights, into a [HealthSnapshot]. A figure
 * per day is Health Connect's own where it has one, asked for between two midnights: grouping by day goes by the time
 * zone in each record instead (S4).
 */
internal class HealthReader @Inject constructor(private val records: HealthRecords, private val clock: Clock) {
    /** Reads only what is [granted]. Throws [HealthReadException]. */
    suspend fun read(first: LocalDate, granted: Set<HealthKind>): HealthSnapshot {
        val days = Days(first, LocalDate.now(clock), clock.zone)
        val exercises =
            if (HealthKind.Exercise in granted) {
                // One that began before the first midnight still belongs to the first day.
                records.exercises(days.start.minus(A_DAY), days.end).filter { it.end > days.start && it.end > it.start }
            } else emptyList()
        val nights =
            if (HealthKind.Sleep in granted) {
                val slept = records.sleep(days.start.minus(BEDTIME), days.end)
                Nights(slept.filter { it.end >= days.start }, days.zone)
            } else null
        val daily = buildMap {
            putAll(totals(days, granted, exercises))
            putAll(averages(days, granted))
            nights?.let { put(DailyMetric.Asleep, it.minutesAsleep()) }
            if (HealthKind.Mindfulness in granted) put(DailyMetric.Mindful, mindfulMinutes(days))
        }
        return HealthSnapshot(
            daily = daily,
            weight = if (HealthKind.Weight in granted) lastWeighings(days) else emptyList(),
            stages = nights?.stages().orEmpty(),
            pressures =
                if (HealthKind.BloodPressure in granted) records.pressures(days.start, days.end) else emptyList(),
            exercises = measured(exercises.filterNot { it.own }, granted),
        )
    }

    private suspend fun totals(
        days: Days,
        granted: Set<HealthKind>,
        exercises: List<ExerciseRecord>,
    ): Map<DailyMetric, List<DailyAmount>> {
        // Without the workouts nobody can tell what was ridden from what was walked: no distance, not a wrong one.
        val wanted = DAY_TOTALS.filterKeys {
            it.kind in granted && (it != HealthTotal.Meters || HealthKind.Exercise in granted)
        }
        if (wanted.isEmpty()) return emptyMap()
        val elsewhere =
            exercises.filter { it.type in ActivityCodes.notOnFoot }.map { Stretch(it.start, it.end) }.joined()
        val found = days.each { day, from, to ->
            val figures = records.totals(wanted.keys, from, to).toMutableMap()
            figures[HealthTotal.Meters]?.let { all ->
                figures[HealthTotal.Meters] = max(0.0, all - metersOf(elsewhere, from, to))
            }
            wanted.mapNotNull { (total, metric) -> figures[total]?.let { metric to DailyAmount(day, metric.of(it)) } }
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

    private suspend fun averages(days: Days, granted: Set<HealthKind>): Map<DailyMetric, List<DailyAmount>> =
        DAY_AVERAGES.filterKeys { it.kind in granted }
            .entries
            .associate { (series, metric) ->
                val byDay = records.series(series, days.start, days.end).groupBy { days.dayOf(it.at) }.toSortedMap()
                metric to
                    byDay.map { (day, readings) -> DailyAmount(day, readings.map { it.value }.average().toTenths()) }
            }

    private suspend fun lastWeighings(days: Days): List<DailyAmount> =
        records
            .series(HealthSeries.WeightKilograms, days.start, days.end)
            .groupBy { days.dayOf(it.at) }
            .toSortedMap()
            .map { (day, weighings) -> DailyAmount(day, weighings.maxBy { it.at }.value.toTenths()) }

    /** iOS `MindfulDays`: a session over midnight belongs to the day it began. */
    private suspend fun mindfulMinutes(days: Days): List<DailyAmount> =
        records
            .mindful(days.start.minus(A_DAY), days.end)
            .joined()
            .filter { it.start >= days.start }
            .groupBy { days.dayOf(it.start) }
            .map { (day, sessions) -> DailyAmount(day, sessions.minutes().roundToLong().toDouble()) }

    private suspend fun measured(exercises: List<ExerciseRecord>, granted: Set<HealthKind>): List<MeasuredExercise> {
        val wanted = EXERCISE_TOTALS.filter { it.kind in granted }.toSet()
        return exercises
            .filter { ActivityCodes.knows(it.type) }
            .map {
                val figures = if (wanted.isEmpty()) emptyMap() else records.totals(wanted, it.start, it.end, it.app)
                MeasuredExercise(it, figures)
            }
    }

    private fun DailyMetric.of(figure: Double): Double =
        when (this) {
            DailyMetric.Distance -> (figure / METERS_PER_KM).toTenths()
            else -> figure.toTenths()
        }

    private companion object {
        /** A night that ends on the first day began the evening before. */
        val BEDTIME: Duration = Duration.ofHours(18)
        val A_DAY: Duration = Duration.ofDays(1)
        const val METERS_PER_KM = 1000.0

        val DAY_TOTALS =
            mapOf(
                HealthTotal.Steps to DailyMetric.Steps,
                HealthTotal.Meters to DailyMetric.Distance,
                HealthTotal.Floors to DailyMetric.Floors,
                HealthTotal.ActiveKilocalories to DailyMetric.ActiveCalories,
                HealthTotal.RestingHeartRate to DailyMetric.RestingHeartRate,
                HealthTotal.WaterMilliliters to DailyMetric.Water,
                HealthTotal.FoodKilocalories to DailyMetric.FoodEnergy,
                HealthTotal.ProteinGrams to DailyMetric.Protein,
                HealthTotal.CarbohydrateGrams to DailyMetric.Carbohydrate,
                HealthTotal.FatGrams to DailyMetric.Fat,
                HealthTotal.VitaminAMicrograms to DailyMetric.VitaminA,
                HealthTotal.VitaminCMilligrams to DailyMetric.VitaminC,
                HealthTotal.VitaminDMicrograms to DailyMetric.VitaminD,
            )
        val DAY_AVERAGES =
            mapOf(
                HealthSeries.Vo2Max to DailyMetric.Vo2Max,
                HealthSeries.HeartRateVariability to DailyMetric.HeartRateVariability,
                HealthSeries.RespiratoryRate to DailyMetric.RespiratoryRate,
                HealthSeries.OxygenPercent to DailyMetric.OxygenSaturation,
            )
        val EXERCISE_TOTALS =
            setOf(
                HealthTotal.ActiveKilocalories,
                HealthTotal.Meters,
                HealthTotal.AverageHeartRate,
                HealthTotal.HighestHeartRate,
                HealthTotal.MetersClimbed,
            )
    }
}

/** The days from [first] to [last] in [zone]. One is 23 or 25 hours long when the clocks change. */
private class Days(private val first: LocalDate, private val last: LocalDate, val zone: ZoneId) {
    val start: Instant = first.atStartOfDay(zone).toInstant()
    val end: Instant = last.plusDays(1).atStartOfDay(zone).toInstant()

    fun dayOf(at: Instant): LocalDate = at.atZone(zone).toLocalDate()

    suspend fun <T> each(read: suspend (day: LocalDate, from: Instant, to: Instant) -> T): List<T> =
        generateSequence(first) { it.plusDays(1) }
            .takeWhile { it <= last }
            .toList()
            .map { read(it, it.atStartOfDay(zone).toInstant(), it.plusDays(1).atStartOfDay(zone).toInstant()) }
}
