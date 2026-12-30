package com.fernandocorreia.khepri.core.health.send

import com.fernandocorreia.khepri.core.api.model.HealthReadingDto
import com.fernandocorreia.khepri.core.api.model.HealthSyncRequestDto
import com.fernandocorreia.khepri.core.api.model.HealthWorkoutDto
import com.fernandocorreia.khepri.core.health.read.DailyMetric
import com.fernandocorreia.khepri.core.health.read.HealthSnapshot
import com.fernandocorreia.khepri.core.health.read.HealthTotal
import com.fernandocorreia.khepri.core.health.read.MeasuredExercise
import com.fernandocorreia.khepri.core.health.read.PressureReading
import com.fernandocorreia.khepri.core.health.read.SleepStage
import com.fernandocorreia.khepri.core.health.read.StageBlock
import com.fernandocorreia.khepri.core.health.read.toTenths
import com.fernandocorreia.khepri.core.model.DailyAmount
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId

/**
 * iOS `HealthPayload`: a snapshot as the requests `POST /health/samples` takes. A day's figure starts at that day's
 * midnight, and the start is what the server replaces by, so a day sent again takes the place of the one before. Every
 * request names its source: without one the server takes it for Apple Health.
 */
internal object HealthPayload {
    /** Readings in one request; months of daily figures fit. The server stops at one megabyte. */
    const val BATCH_SIZE = 2_000
    private const val SECONDS_PER_MINUTE = 60.0
    private const val SECONDS_PER_HOUR = 3_600.0
    private const val METERS_PER_KM = 1_000.0

    /** Nothing at all makes no request: the server refuses an empty one. */
    fun requests(snapshot: HealthSnapshot, zone: ZoneId): List<HealthSyncRequestDto> {
        val readings =
            snapshot.daily.flatMap { (metric, days) -> days.mapNotNull { it.reading(metric, zone) } } +
                snapshot.pressures.flatMap { it.readings() } +
                snapshot.weight.filter { it.value > 0 }.map { it.weighing(zone) } +
                snapshot.stages.mapNotNull { it.reading() }
        val workouts = snapshot.exercises.mapNotNull { it.workout() }
        val batches = readings.chunked(BATCH_SIZE)
        return when {
            batches.isNotEmpty() ->
                // Workouts ride with the first batch.
                batches.mapIndexed { index, batch -> request(batch, if (index == 0) workouts else emptyList()) }
            workouts.isNotEmpty() -> listOf(request(emptyList(), workouts))
            else -> emptyList()
        }
    }

    private fun request(readings: List<HealthReadingDto>, workouts: List<HealthWorkoutDto>) =
        HealthSyncRequestDto(HealthSyncRequestDto.Source.HEALTH_CONNECT, readings, workouts)

    /** A zero is a day without data, except on foot: there it is all that is left of a day whose ride came in late. */
    private fun DailyAmount.reading(metric: DailyMetric, zone: ZoneId): HealthReadingDto? =
        if (value > 0 || metric == DailyMetric.Distance) {
            HealthReadingDto(metric.wire, value, metric.unit, day.midnight(zone), day.plusDays(1).midnight(zone))
        } else null

    /** A weighing is an instant, and the day's start keeps one a day. */
    private fun DailyAmount.weighing(zone: ZoneId) = HealthReadingDto("body_mass", value, "kg", day.midnight(zone))

    private fun PressureReading.readings(): List<HealthReadingDto> =
        if (systolic > 0 && diastolic > 0) {
            listOf(
                HealthReadingDto("bp_systolic", systolic, "mmHg", at),
                HealthReadingDto("bp_diastolic", diastolic, "mmHg", at),
            )
        } else emptyList()

    /** One reading a block, starting where the block does, so a night read again replaces itself. */
    private fun StageBlock.reading(): HealthReadingDto? {
        val name =
            when (stage) {
                SleepStage.Deep -> "sleep_deep"
                SleepStage.Rem -> "sleep_rem"
                SleepStage.Light -> "sleep_core"
                SleepStage.Awake -> "sleep_awake"
                SleepStage.Asleep,
                SleepStage.OutOfBed -> return null
            }
        return HealthReadingDto(
            name,
            (Duration.between(start, end).seconds / SECONDS_PER_MINUTE).toTenths(),
            "min",
            start,
            end,
        )
    }

    private fun MeasuredExercise.workout(): HealthWorkoutDto? {
        val hours = Duration.between(record.start, record.end).seconds / SECONDS_PER_HOUR
        val meters = measured(HealthTotal.Meters)
        val kmh = meters?.let { it / METERS_PER_KM / hours }
        val code = ActivityCodes.codeFor(record.type, kmh) ?: return null
        return HealthWorkoutDto(
            activityCode = code,
            externalId = record.id,
            startedAt = record.start,
            endedAt = record.end,
            calories = measured(HealthTotal.ActiveKilocalories),
            distanceM = meters,
            avgHeartRate = measured(HealthTotal.AverageHeartRate),
            maxHeartRate = measured(HealthTotal.HighestHeartRate),
            elevationM = measured(HealthTotal.MetersClimbed),
            indoor = ActivityCodes.indoor(record.type),
        )
    }

    /** Zero is "not measured", which the server keeps as unknown and not as a zero. */
    private fun MeasuredExercise.measured(total: HealthTotal): Double? = figures[total]?.takeIf { it > 0 }

    private fun LocalDate.midnight(zone: ZoneId) = atStartOfDay(zone).toInstant()
}
