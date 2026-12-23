package com.fernandocorreia.khepri.feature.workout.data.local

import com.fernandocorreia.khepri.core.common.WireJson
import com.fernandocorreia.khepri.core.database.workout.WorkoutSnapshot
import com.fernandocorreia.khepri.core.database.workout.WorkoutSnapshots
import com.fernandocorreia.khepri.feature.workout.domain.model.OwedEnd
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import com.fernandocorreia.khepri.feature.workout.domain.session.WorkoutStore
import java.time.Clock
import java.time.DateTimeException
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import kotlinx.serialization.json.Json

/** One row of the database. With a disk that cannot be written the workout goes on, and does not outlive the app. */
internal class RoomWorkoutStore
@Inject
constructor(
    private val rows: WorkoutSnapshots,
    private val ends: RoomOwedEnds,
    @WireJson private val json: Json,
    private val clock: Clock,
) : WorkoutStore {
    override suspend fun load(): Workout? = onDisk {
        rows.read()?.let { row ->
            val workout = read(row)
            val age = Duration.between(row.savedAt, clock.instant())
            workout?.takeIf { age <= LONGEST } ?: null.also { drop(workout, row.savedAt) }
        }
    }

    /** One left alone too long is gone, and the server's timer with it. */
    private suspend fun drop(workout: Workout?, at: Instant) {
        workout
            ?.recorded
            ?.takeIf { it.isOpen }
            ?.let { session ->
                ends.add(OwedEnd(session.id, workout.startedAt, at, workout.movingTime(at), discarded = true))
            }
        rows.clear()
    }

    override suspend fun save(workout: Workout) {
        val text = json.encodeToString(StoredWorkout.serializer(), StoredWorkout.of(workout))
        onDisk { rows.write { WorkoutSnapshot(it, StoredWorkout.VERSION, clock.instant(), text) } }
    }

    override suspend fun clear() {
        onDisk { rows.clear() }
    }

    private fun read(row: WorkoutSnapshot): Workout? {
        return try {
            json
                .takeIf { row.version == StoredWorkout.VERSION }
                ?.decodeFromString(StoredWorkout.serializer(), row.json)
                ?.toWorkout()
        } catch (expected: IllegalArgumentException) {
            null
        } catch (expected: DateTimeException) {
            null
        }
    }

    private companion object {
        /** One not touched for this long was abandoned, not paused. */
        val LONGEST: Duration = Duration.ofHours(12)
    }
}
