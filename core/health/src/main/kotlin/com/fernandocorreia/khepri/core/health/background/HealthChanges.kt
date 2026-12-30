package com.fernandocorreia.khepri.core.health.background

import androidx.health.connect.client.HealthConnectFeatures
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
import androidx.health.connect.client.request.ChangesTokenRequest
import com.fernandocorreia.khepri.core.health.HealthKind
import com.fernandocorreia.khepri.core.health.HealthUse
import com.fernandocorreia.khepri.core.health.read.HealthConnectPhone
import com.fernandocorreia.khepri.core.health.read.HealthReadException
import javax.inject.Inject
import kotlin.reflect.KClass

/** What a sync needs to run while nobody has the app open. Every call throws [HealthReadException] and nothing else. */
internal interface HealthChanges {
    /** Whether this phone's Health Connect can be read in the background at all. An early Android 14's cannot. */
    val canRead: Boolean

    /**
     * Whether it can and the person allowed it. Asked before every read in the background: where it cannot, Health
     * Connect answers with nothing instead of refusing.
     */
    suspend fun mayRead(): Boolean

    /** A mark at what is there now of [kinds], to ask [anySince] later. It holds no data. */
    suspend fun mark(kinds: Set<HealthKind>): String

    /** Whether anything was written, changed or deleted since [mark]. One that is too old says yes. */
    suspend fun anySince(mark: String): Boolean
}

internal class HealthConnectChanges @Inject constructor(private val phone: HealthConnectPhone) : HealthChanges {
    override val canRead: Boolean
        get() = phone.can(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND)

    override suspend fun mayRead(): Boolean = canRead && HealthUse.ReadInBackground.permission in phone.allowed()

    override suspend fun mark(kinds: Set<HealthKind>): String = phone.asking {
        phone.client.getChangesToken(ChangesTokenRequest(kinds.map { it.record() }.toSet()))
    }

    override suspend fun anySince(mark: String): Boolean = phone.asking {
        val answer = phone.client.getChanges(mark)
        answer.changesTokenExpired || answer.changes.isNotEmpty() || answer.hasMore
    }
}

@OptIn(ExperimentalMindfulnessSessionApi::class)
private fun HealthKind.record(): KClass<out Record> =
    when (this) {
        HealthKind.Steps -> StepsRecord::class
        HealthKind.Distance -> DistanceRecord::class
        HealthKind.Floors -> FloorsClimbedRecord::class
        HealthKind.Elevation -> ElevationGainedRecord::class
        HealthKind.ActiveCalories -> ActiveCaloriesBurnedRecord::class
        HealthKind.Exercise -> ExerciseSessionRecord::class
        HealthKind.Vo2Max -> Vo2MaxRecord::class
        HealthKind.HeartRate -> HeartRateRecord::class
        HealthKind.RestingHeartRate -> RestingHeartRateRecord::class
        HealthKind.HeartRateVariability -> HeartRateVariabilityRmssdRecord::class
        HealthKind.RespiratoryRate -> RespiratoryRateRecord::class
        HealthKind.OxygenSaturation -> OxygenSaturationRecord::class
        HealthKind.BloodPressure -> BloodPressureRecord::class
        HealthKind.Sleep -> SleepSessionRecord::class
        HealthKind.Mindfulness -> MindfulnessSessionRecord::class
        HealthKind.Hydration -> HydrationRecord::class
        HealthKind.Nutrition -> NutritionRecord::class
        HealthKind.Weight -> WeightRecord::class
    }
