package com.fernandocorreia.khepri.core.health.read

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.aggregate.AggregateMetric
import androidx.health.connect.client.aggregate.AggregationResult
import androidx.health.connect.client.feature.ExperimentalMindfulnessSessionApi
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.BloodPressureRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ElevationGainedRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.FloorsClimbedRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.HydrationRecord
import androidx.health.connect.client.records.MindfulnessSessionRecord
import androidx.health.connect.client.records.NutritionRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.Vo2MaxRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.fernandocorreia.khepri.core.common.HealthAvailability
import com.fernandocorreia.khepri.core.health.HealthKind
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import javax.inject.Inject
import kotlin.reflect.KClass
import kotlinx.coroutines.CancellationException

/** The only class that names a Health Connect record. */
@OptIn(ExperimentalMindfulnessSessionApi::class)
internal class HealthConnectRecords @Inject constructor(@ApplicationContext private val context: Context) :
    HealthRecords {
    /** Not made before it is needed: without Health Connect on the phone it cannot be, and it is tried again. */
    private val client by lazy { HealthConnectClient.getOrCreate(context) }

    override val availability: HealthAvailability
        get() =
            when (HealthConnectClient.getSdkStatus(context)) {
                HealthConnectClient.SDK_AVAILABLE -> HealthAvailability.Available
                HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthAvailability.NeedsInstall
                else -> HealthAvailability.Unavailable
            }

    override fun supported(): Set<HealthKind> {
        val mindfulness =
            availability == HealthAvailability.Available &&
                client.features.getFeatureStatus(HealthConnectFeatures.FEATURE_MINDFULNESS_SESSION) ==
                    HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
        return HealthKind.entries.filter { it != HealthKind.Mindfulness || mindfulness }.toSet()
    }

    override suspend fun granted(): Set<HealthKind> = reading {
        val allowed = client.permissionController.getGrantedPermissions()
        supported().filter { it.permission in allowed }.toSet()
    }

    override suspend fun totals(
        totals: Set<HealthTotal>,
        from: Instant,
        to: Instant,
        app: String?,
    ): Map<HealthTotal, Double> = reading {
        val figures = totals.associateWith { it.figure() }
        val origins = setOfNotNull(app?.let(::DataOrigin))
        val metrics = figures.values.map { it.metric }.toSet()
        val result = client.aggregate(AggregateRequest(metrics, TimeRangeFilter.between(from, to), origins))
        figures.mapNotNull { (total, figure) -> figure.of(result)?.let { total to it } }.toMap()
    }

    override suspend fun series(series: HealthSeries, from: Instant, to: Instant): List<HealthReading> = reading {
        when (series) {
            HealthSeries.Vo2Max ->
                all(Vo2MaxRecord::class, from, to).map { HealthReading(it.time, it.vo2MillilitersPerMinuteKilogram) }
            HealthSeries.HeartRateVariability ->
                all(HeartRateVariabilityRmssdRecord::class, from, to).map {
                    HealthReading(it.time, it.heartRateVariabilityMillis)
                }
            HealthSeries.RespiratoryRate ->
                all(RespiratoryRateRecord::class, from, to).map { HealthReading(it.time, it.rate) }
            HealthSeries.OxygenPercent ->
                all(OxygenSaturationRecord::class, from, to).map { HealthReading(it.time, it.percentage.value) }
            HealthSeries.WeightKilograms ->
                all(WeightRecord::class, from, to).map { HealthReading(it.time, it.weight.inKilograms) }
        }
    }

    override suspend fun pressures(from: Instant, to: Instant): List<PressureReading> = reading {
        all(BloodPressureRecord::class, from, to).map {
            PressureReading(it.time, it.systolic.inMillimetersOfMercury, it.diastolic.inMillimetersOfMercury)
        }
    }

    /** Read one by one: the client has a total for them and then refuses to ask Android for it (1.1.0). */
    override suspend fun mindful(from: Instant, to: Instant): List<Stretch> = reading {
        all(MindfulnessSessionRecord::class, from, to).map { Stretch(it.startTime, it.endTime) }
    }

    override suspend fun sleep(from: Instant, to: Instant): List<SleepRecord> = reading {
        all(SleepSessionRecord::class, from, to).map { night ->
            SleepRecord(
                app = night.metadata.dataOrigin.packageName,
                start = night.startTime,
                end = night.endTime,
                stages = night.stages.map { StageBlock(stage(it.stage), it.startTime, it.endTime) },
            )
        }
    }

    override suspend fun exercises(from: Instant, to: Instant): List<ExerciseRecord> = reading {
        all(ExerciseSessionRecord::class, from, to).map {
            val app = it.metadata.dataOrigin.packageName
            ExerciseRecord(it.metadata.id, app, it.exerciseType, it.startTime, it.endTime, app == context.packageName)
        }
    }

    private suspend fun <T : Record> all(type: KClass<T>, from: Instant, to: Instant): List<T> = buildList {
        var page: String? = null
        do {
            val answer =
                client.readRecords(ReadRecordsRequest(type, TimeRangeFilter.between(from, to), pageToken = page))
            addAll(answer.records)
            page = answer.pageToken
        } while (!page.isNullOrEmpty())
    }

    /** The client throws security, remote, state and argument errors of its own; above this class they are one. */
    private inline fun <T> reading(read: () -> T): T =
        try {
            read()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (expected: Exception) {
            throw HealthReadException(expected)
        }

    private companion object {
        fun stage(type: Int): SleepStage =
            when (type) {
                SleepSessionRecord.STAGE_TYPE_DEEP -> SleepStage.Deep
                SleepSessionRecord.STAGE_TYPE_REM -> SleepStage.Rem
                SleepSessionRecord.STAGE_TYPE_LIGHT -> SleepStage.Light
                SleepSessionRecord.STAGE_TYPE_AWAKE,
                SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED -> SleepStage.Awake
                SleepSessionRecord.STAGE_TYPE_OUT_OF_BED -> SleepStage.OutOfBed
                else -> SleepStage.Asleep
            }
    }
}

/** A Health Connect metric with the unit the app counts it in. */
private class Figure<T : Any>(val metric: AggregateMetric<T>, private val inUnit: (T) -> Double) {
    fun of(result: AggregationResult): Double? = result[metric]?.let(inUnit)
}

private fun HealthTotal.figure(): Figure<*> =
    when (this) {
        HealthTotal.Steps -> Figure(StepsRecord.COUNT_TOTAL) { it.toDouble() }
        HealthTotal.Meters -> Figure(DistanceRecord.DISTANCE_TOTAL) { it.inMeters }
        HealthTotal.Floors -> Figure(FloorsClimbedRecord.FLOORS_CLIMBED_TOTAL) { it }
        HealthTotal.MetersClimbed -> Figure(ElevationGainedRecord.ELEVATION_GAINED_TOTAL) { it.inMeters }
        HealthTotal.ActiveKilocalories -> Figure(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL) { it.inKilocalories }
        HealthTotal.AverageHeartRate -> Figure(HeartRateRecord.BPM_AVG) { it.toDouble() }
        HealthTotal.HighestHeartRate -> Figure(HeartRateRecord.BPM_MAX) { it.toDouble() }
        HealthTotal.RestingHeartRate -> Figure(RestingHeartRateRecord.BPM_AVG) { it.toDouble() }
        HealthTotal.WaterMilliliters -> Figure(HydrationRecord.VOLUME_TOTAL) { it.inMilliliters }
        HealthTotal.FoodKilocalories -> Figure(NutritionRecord.ENERGY_TOTAL) { it.inKilocalories }
        HealthTotal.ProteinGrams -> Figure(NutritionRecord.PROTEIN_TOTAL) { it.inGrams }
        HealthTotal.CarbohydrateGrams -> Figure(NutritionRecord.TOTAL_CARBOHYDRATE_TOTAL) { it.inGrams }
        HealthTotal.FatGrams -> Figure(NutritionRecord.TOTAL_FAT_TOTAL) { it.inGrams }
        HealthTotal.VitaminAMicrograms -> Figure(NutritionRecord.VITAMIN_A_TOTAL) { it.inMicrograms }
        HealthTotal.VitaminCMilligrams -> Figure(NutritionRecord.VITAMIN_C_TOTAL) { it.inMilligrams }
        HealthTotal.VitaminDMicrograms -> Figure(NutritionRecord.VITAMIN_D_TOTAL) { it.inMicrograms }
    }
