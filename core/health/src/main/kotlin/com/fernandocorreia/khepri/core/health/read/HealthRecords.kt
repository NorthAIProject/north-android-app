package com.fernandocorreia.khepri.core.health.read

import com.fernandocorreia.khepri.core.common.HealthAvailability
import com.fernandocorreia.khepri.core.health.HealthKind
import java.io.IOException
import java.time.Instant

/** A figure Health Connect adds up, or averages, by itself, and the permission it takes. */
internal enum class HealthTotal(val kind: HealthKind) {
    Steps(HealthKind.Steps),
    Meters(HealthKind.Distance),
    Floors(HealthKind.Floors),
    MetersClimbed(HealthKind.Elevation),
    ActiveKilocalories(HealthKind.ActiveCalories),
    AverageHeartRate(HealthKind.HeartRate),
    HighestHeartRate(HealthKind.HeartRate),
    RestingHeartRate(HealthKind.RestingHeartRate),
    WaterMilliliters(HealthKind.Hydration),
    FoodKilocalories(HealthKind.Nutrition),
    ProteinGrams(HealthKind.Nutrition),
    CarbohydrateGrams(HealthKind.Nutrition),
    FatGrams(HealthKind.Nutrition),
    VitaminAMicrograms(HealthKind.Nutrition),
    VitaminCMilligrams(HealthKind.Nutrition),
    VitaminDMicrograms(HealthKind.Nutrition),
}

/** A kind Health Connect has no figure for: read one by one. */
internal enum class HealthSeries(val kind: HealthKind) {
    Vo2Max(HealthKind.Vo2Max),
    HeartRateVariability(HealthKind.HeartRateVariability),
    RespiratoryRate(HealthKind.RespiratoryRate),
    OxygenPercent(HealthKind.OxygenSaturation),
    WeightKilograms(HealthKind.Weight),
}

internal data class HealthReading(val at: Instant, val value: Double)

/** From [start] to [end]. */
internal data class Stretch(val start: Instant, val end: Instant)

internal data class PressureReading(val at: Instant, val systolic: Double, val diastolic: Double)

internal enum class SleepStage {
    Deep,
    Rem,
    Light,
    Awake,

    /** Asleep, without saying how deeply. */
    Asleep,

    /** Not in bed: neither asleep nor a stage. */
    OutOfBed,
}

internal data class StageBlock(val stage: SleepStage, val start: Instant, val end: Instant)

/** One night or nap as [app] wrote it. No [stages]: it only said when. */
internal data class SleepRecord(
    val app: String,
    val start: Instant,
    val end: Instant,
    val stages: List<StageBlock> = emptyList(),
)

/** A workout as [app] wrote it; [type] is one of Health Connect's own numbers. */
internal data class ExerciseRecord(
    val id: String,
    val app: String,
    val type: Int,
    val start: Instant,
    val end: Instant,
    /** This app wrote it, so the server has it already. */
    val own: Boolean = false,
)

/** A call Health Connect refused or could not answer. */
internal class HealthReadException(cause: Throwable) : IOException(cause)

/**
 * Health Connect in plain types. Only what [granted] names may be asked for: one refused kind fails a whole call. Every
 * call throws [HealthReadException] and nothing else. With the app in the background an answer may be empty instead of
 * refused (`docs/spikes/S4-health-connect.md`), so a caller checks that the app stayed in front.
 */
internal interface HealthRecords {
    val availability: HealthAvailability

    /** The kinds this phone's version of Health Connect has. */
    fun supported(): Set<HealthKind>

    suspend fun granted(): Set<HealthKind>

    /** [totals] between two instants, of one [app] or of all; a figure nothing was recorded for is left out. */
    suspend fun totals(
        totals: Set<HealthTotal>,
        from: Instant,
        to: Instant,
        app: String? = null,
    ): Map<HealthTotal, Double>

    suspend fun series(series: HealthSeries, from: Instant, to: Instant): List<HealthReading>

    suspend fun pressures(from: Instant, to: Instant): List<PressureReading>

    /** Every session of mindfulness, by any app. */
    suspend fun mindful(from: Instant, to: Instant): List<Stretch>

    suspend fun sleep(from: Instant, to: Instant): List<SleepRecord>

    suspend fun exercises(from: Instant, to: Instant): List<ExerciseRecord>
}
