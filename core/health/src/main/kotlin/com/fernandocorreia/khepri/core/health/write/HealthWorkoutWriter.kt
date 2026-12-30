package com.fernandocorreia.khepri.core.health.write

import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import com.fernandocorreia.khepri.core.common.HealthAvailability
import com.fernandocorreia.khepri.core.common.HealthWorkouts
import com.fernandocorreia.khepri.core.health.HealthUse
import com.fernandocorreia.khepri.core.health.read.HealthConnectPhone
import com.fernandocorreia.khepri.core.health.read.HealthReadException
import com.fernandocorreia.khepri.core.health.read.answered
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/** Where a finished workout is written. Every call throws [HealthReadException] and nothing else. */
internal interface WorkoutRecords {
    /** Health Connect is there and the person allowed it. */
    suspend fun mayWrite(): Boolean

    /** Strength training from [start] to [end], in [zone]. The same [id] again leaves one. */
    suspend fun write(id: String, start: Instant, end: Instant, zone: ZoneId)
}

/** iOS `HealthWorkoutWriter`. The sync leaves out what this app wrote, so nothing comes back. */
internal class HealthWorkoutWriter @Inject constructor(private val records: WorkoutRecords, private val clock: Clock) :
    HealthWorkouts {
    override suspend fun save(start: Instant, end: Instant) {
        if (end <= start) return
        try {
            answered(LIMIT) {
                if (records.mayWrite()) records.write("workout-${start.toEpochMilli()}", start, end, clock.zone)
            }
        } catch (expected: HealthReadException) {
            // The person can do nothing about it, and the workout is on the server.
        }
    }

    private companion object {
        val LIMIT = 10.seconds
    }
}

internal class HealthConnectWorkouts @Inject constructor(private val phone: HealthConnectPhone) : WorkoutRecords {
    override suspend fun mayWrite(): Boolean =
        phone.asking { phone.availability } == HealthAvailability.Available &&
            HealthUse.SaveWorkouts.permission in phone.allowed()

    override suspend fun write(id: String, start: Instant, end: Instant, zone: ZoneId) {
        phone.asking {
            val workout =
                ExerciseSessionRecord(
                    startTime = start,
                    startZoneOffset = zone.rules.getOffset(start),
                    endTime = end,
                    endZoneOffset = zone.rules.getOffset(end),
                    metadata = Metadata.activelyRecorded(Device(type = Device.TYPE_PHONE), clientRecordId = id),
                    exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
                )
            phone.client.insertRecords(listOf(workout))
        }
    }
}
