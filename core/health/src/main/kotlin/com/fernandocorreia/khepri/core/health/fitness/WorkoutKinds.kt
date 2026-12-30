package com.fernandocorreia.khepri.core.health.fitness

import androidx.health.connect.client.records.ExerciseSessionRecord as Exercise
import com.fernandocorreia.khepri.core.model.WorkoutKind

private val kinds =
    mapOf(
        Exercise.EXERCISE_TYPE_WALKING to WorkoutKind.Walk,
        Exercise.EXERCISE_TYPE_RUNNING to WorkoutKind.Run,
        Exercise.EXERCISE_TYPE_RUNNING_TREADMILL to WorkoutKind.Run,
        Exercise.EXERCISE_TYPE_BIKING to WorkoutKind.Ride,
        Exercise.EXERCISE_TYPE_BIKING_STATIONARY to WorkoutKind.Ride,
        Exercise.EXERCISE_TYPE_HIKING to WorkoutKind.Hike,
        Exercise.EXERCISE_TYPE_SWIMMING_POOL to WorkoutKind.Swim,
        Exercise.EXERCISE_TYPE_SWIMMING_OPEN_WATER to WorkoutKind.Swim,
        Exercise.EXERCISE_TYPE_ROWING to WorkoutKind.Row,
        Exercise.EXERCISE_TYPE_ROWING_MACHINE to WorkoutKind.Row,
        Exercise.EXERCISE_TYPE_ELLIPTICAL to WorkoutKind.Elliptical,
        Exercise.EXERCISE_TYPE_STRENGTH_TRAINING to WorkoutKind.Strength,
        Exercise.EXERCISE_TYPE_WEIGHTLIFTING to WorkoutKind.Strength,
        Exercise.EXERCISE_TYPE_CALISTHENICS to WorkoutKind.Strength,
        Exercise.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING to WorkoutKind.Hiit,
        Exercise.EXERCISE_TYPE_YOGA to WorkoutKind.Yoga,
        Exercise.EXERCISE_TYPE_PILATES to WorkoutKind.Pilates,
        Exercise.EXERCISE_TYPE_STRETCHING to WorkoutKind.Stretching,
        Exercise.EXERCISE_TYPE_DANCING to WorkoutKind.Dance,
        Exercise.EXERCISE_TYPE_STAIR_CLIMBING to WorkoutKind.Stairs,
        Exercise.EXERCISE_TYPE_STAIR_CLIMBING_MACHINE to WorkoutKind.Stairs,
    )

/** iOS `FitnessWorkout.name(for:)`, from Health Connect's types. It has none for core training or mixed cardio. */
internal fun workoutKind(type: Int): WorkoutKind = kinds[type] ?: WorkoutKind.Other
