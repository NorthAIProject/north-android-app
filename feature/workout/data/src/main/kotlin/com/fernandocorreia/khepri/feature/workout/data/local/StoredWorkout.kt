package com.fernandocorreia.khepri.feature.workout.data.local

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.WorkoutDay
import com.fernandocorreia.khepri.core.model.WorkoutExercise
import com.fernandocorreia.khepri.feature.workout.domain.model.LoggedSet
import com.fernandocorreia.khepri.feature.workout.domain.model.PastSet
import com.fernandocorreia.khepri.feature.workout.domain.model.Pause
import com.fernandocorreia.khepri.feature.workout.domain.model.RecordedSession
import com.fernandocorreia.khepri.feature.workout.domain.model.SetKind
import com.fernandocorreia.khepri.feature.workout.domain.model.SetUpload
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import com.fernandocorreia.khepri.feature.workout.domain.model.WorkoutNotice
import com.fernandocorreia.khepri.feature.workout.domain.model.WorkoutPhase
import java.time.Duration
import java.time.Instant
import kotlinx.serialization.Serializable

/**
 * A workout under way as it is written to disk. Times are ISO text at full precision. Raise [VERSION] when the shape or
 * a meaning changes: one of another version is thrown away, never half read.
 */
@Serializable
internal data class StoredWorkout(
    val weekday: String,
    val focus: String,
    val exercises: List<StoredExercise>,
    val startedAt: String,
    val restEndsAt: String? = null,
    val exerciseIndex: Int,
    val setNumber: Int,
    val completedSets: Int,
    val pausedAt: String? = null,
    val restLeft: String? = null,
    val pausedTotal: String,
    val recorded: StoredSession? = null,
    val notice: StoredNotice? = null,
    val logged: List<StoredSet>,
    val lastTime: Map<String, List<StoredPastSet>>,
) {
    fun toWorkout(): Workout =
        Workout(
            day = WorkoutDay(weekday, focus, exercises.map { it.toExercise() }),
            startedAt = Instant.parse(startedAt),
            phase = restEndsAt?.let { WorkoutPhase.Resting(Instant.parse(it)) } ?: WorkoutPhase.Working,
            exerciseIndex = exerciseIndex,
            setNumber = setNumber,
            completedSets = completedSets,
            pause = pausedAt?.let { Pause(Instant.parse(it), restLeft?.let(Duration::parse)) },
            pausedTotal = Duration.parse(pausedTotal),
            recorded = recorded?.toSession(),
            notice = notice?.toNotice(),
            logged = logged.map { it.toSet() },
            lastTime = lastTime.mapValues { (_, sets) -> sets.map { it.toSet() } },
        )

    companion object {
        const val VERSION = 1

        fun of(workout: Workout) =
            StoredWorkout(
                weekday = workout.day.weekday,
                focus = workout.day.focus,
                exercises = workout.exercises.map { StoredExercise.of(it) },
                startedAt = workout.startedAt.toString(),
                restEndsAt = workout.restEndsAt?.toString(),
                exerciseIndex = workout.exerciseIndex,
                setNumber = workout.setNumber,
                completedSets = workout.completedSets,
                pausedAt = workout.pause?.since?.toString(),
                restLeft = workout.pause?.restLeft?.toString(),
                pausedTotal = workout.pausedTotal.toString(),
                recorded = workout.recorded?.let { StoredSession.of(it) },
                notice = workout.notice?.let { StoredNotice.of(it) },
                logged = workout.logged.map { StoredSet.of(it) },
                lastTime = workout.lastTime.mapValues { (_, sets) -> sets.map { StoredPastSet.of(it) } },
            )
    }
}

@Serializable
internal data class StoredExercise(
    val name: String,
    val sets: Int,
    val reps: String,
    val restSeconds: Int,
    val formCues: String? = null,
    val slug: String? = null,
    val hasArt: Boolean = false,
) {
    fun toExercise() = WorkoutExercise(name, sets, reps, restSeconds, formCues, slug, hasArt)

    companion object {
        fun of(it: WorkoutExercise) =
            StoredExercise(it.name, it.sets, it.reps, it.restSeconds, it.formCues, it.catalogSlug, it.hasArt)
    }
}

@Serializable
internal data class StoredSession(
    val id: String,
    val name: String,
    val status: RecordedSession.Status,
    val calories: Double? = null,
) {
    fun toSession() = RecordedSession(id, name, status, calories)

    companion object {
        fun of(it: RecordedSession) = StoredSession(it.id, it.activityName, it.status, it.caloriesBurned)
    }
}

/** What has words of its own is kept: another session's name, or the server's refusal. */
@Serializable
internal data class StoredNotice(
    val continuing: String? = null,
    val message: String? = null,
    val fields: Map<String, String> = emptyMap(),
) {
    fun toNotice(): WorkoutNotice? =
        continuing?.let { WorkoutNotice.Continuing(it) }
            ?: message?.let { WorkoutNotice.NotRecorded(AppError.FieldValidation(it, fields)) }

    companion object {
        fun of(notice: WorkoutNotice): StoredNotice? {
            val refusal = (notice as? WorkoutNotice.NotRecorded)?.error as? AppError.FieldValidation
            return when {
                notice is WorkoutNotice.Continuing -> StoredNotice(continuing = notice.activityName)
                refusal != null -> StoredNotice(message = refusal.message, fields = refusal.fields)
                else -> null
            }
        }
    }
}

@Serializable
internal data class StoredSet(
    val id: String,
    val key: String,
    val name: String,
    val slug: String? = null,
    val number: Int,
    val weightKg: Double,
    val reps: Int,
    val kind: SetKind,
    val rir: Int? = null,
    val at: String,
    val serverId: String? = null,
    val failed: Boolean = false,
) {
    fun toSet(): LoggedSet {
        val upload = serverId?.let { SetUpload.Saved(it) } ?: if (failed) SetUpload.Failed else SetUpload.Pending
        return LoggedSet(id, key, name, slug, number, weightKg, reps, kind, rir, Instant.parse(at), upload)
    }

    companion object {
        fun of(it: LoggedSet) =
            StoredSet(
                id = it.id,
                key = it.exerciseKey,
                name = it.exerciseName,
                slug = it.exerciseSlug,
                number = it.setNumber,
                weightKg = it.weightKg,
                reps = it.reps,
                kind = it.kind,
                rir = it.rir,
                at = it.performedAt.toString(),
                serverId = (it.upload as? SetUpload.Saved)?.id,
                failed = it.upload == SetUpload.Failed,
            )
    }
}

@Serializable
internal data class StoredPastSet(
    val number: Int,
    val weightKg: Double,
    val reps: Int,
    val kind: SetKind,
    val rir: Int? = null,
) {
    fun toSet() = PastSet(number, weightKg, reps, kind, rir)

    companion object {
        fun of(it: PastSet) = StoredPastSet(it.setNumber, it.weightKg, it.reps, it.kind, it.rir)
    }
}
