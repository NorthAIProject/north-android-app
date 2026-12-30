package com.fernandocorreia.khepri.core.health.send

import androidx.health.connect.client.records.ExerciseSessionRecord as Exercise

/**
 * iOS `HealthActivityMapping`: the server's activity code for one of Health Connect's workout types. Where the server's
 * table grades by speed, the workout's own distance and time pick the grade. A type the server has no equivalent for
 * has no code and is not sent: a guess would put wrong calories in front of the coach.
 */
internal object ActivityCodes {
    private const val EASY_RUN = 8.9
    private const val STEADY_RUN = 10.5
    private const val FAST_RUN = 13.0
    private const val STROLL = 4.0
    private const val STEADY_WALK = 5.6
    private const val EASY_RIDE = 16.0
    private const val STEADY_RIDE = 19.0

    private val byType =
        mapOf(
            Exercise.EXERCISE_TYPE_BIKING_STATIONARY to "cycling_stationary_moderate",
            Exercise.EXERCISE_TYPE_HIKING to "hiking",
            Exercise.EXERCISE_TYPE_SWIMMING_POOL to "swimming_moderate",
            Exercise.EXERCISE_TYPE_SWIMMING_OPEN_WATER to "swimming_moderate",
            Exercise.EXERCISE_TYPE_ROWING to "rowing_moderate",
            Exercise.EXERCISE_TYPE_ROWING_MACHINE to "rowing_moderate",
            Exercise.EXERCISE_TYPE_ELLIPTICAL to "elliptical",
            Exercise.EXERCISE_TYPE_STAIR_CLIMBING to "stair_climbing",
            Exercise.EXERCISE_TYPE_STAIR_CLIMBING_MACHINE to "stair_climbing",
            Exercise.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING to "hiit",
            Exercise.EXERCISE_TYPE_DANCING to "dancing",
            Exercise.EXERCISE_TYPE_STRENGTH_TRAINING to "strength_training",
            Exercise.EXERCISE_TYPE_WEIGHTLIFTING to "strength_training",
            Exercise.EXERCISE_TYPE_CALISTHENICS to "calisthenics",
            Exercise.EXERCISE_TYPE_YOGA to "yoga",
            Exercise.EXERCISE_TYPE_PILATES to "pilates",
            Exercise.EXERCISE_TYPE_STRETCHING to "stretching",
            Exercise.EXERCISE_TYPE_BASKETBALL to "basketball",
            Exercise.EXERCISE_TYPE_SOCCER to "soccer",
            Exercise.EXERCISE_TYPE_TENNIS to "tennis",
            Exercise.EXERCISE_TYPE_TABLE_TENNIS to "table_tennis",
            Exercise.EXERCISE_TYPE_VOLLEYBALL to "volleyball",
            Exercise.EXERCISE_TYPE_BASEBALL to "baseball_softball",
            Exercise.EXERCISE_TYPE_SOFTBALL to "baseball_softball",
            Exercise.EXERCISE_TYPE_GOLF to "golf",
            Exercise.EXERCISE_TYPE_ICE_HOCKEY to "ice_hockey",
            Exercise.EXERCISE_TYPE_BOXING to "boxing",
            Exercise.EXERCISE_TYPE_MARTIAL_ARTS to "martial_arts",
            Exercise.EXERCISE_TYPE_ROCK_CLIMBING to "climbing",
            Exercise.EXERCISE_TYPE_SKIING to "skiing",
            Exercise.EXERCISE_TYPE_SNOWBOARDING to "skiing",
            Exercise.EXERCISE_TYPE_SURFING to "surfing",
            Exercise.EXERCISE_TYPE_SAILING to "sailing",
            Exercise.EXERCISE_TYPE_PADDLING to "canoeing_moderate",
        )

    /** Health Connect has no "indoors": only these two say so by themselves. */
    private val indoors = setOf(Exercise.EXERCISE_TYPE_RUNNING_TREADMILL, Exercise.EXERCISE_TYPE_BIKING_STATIONARY)

    /** What covers ground without walking or running it. Health Connect keeps one distance for every sport. */
    val notOnFoot: Set<Int> =
        setOf(
            Exercise.EXERCISE_TYPE_BIKING,
            Exercise.EXERCISE_TYPE_BIKING_STATIONARY,
            Exercise.EXERCISE_TYPE_ELLIPTICAL,
            Exercise.EXERCISE_TYPE_ICE_SKATING,
            Exercise.EXERCISE_TYPE_SKATING,
            Exercise.EXERCISE_TYPE_ROLLER_HOCKEY,
            Exercise.EXERCISE_TYPE_ICE_HOCKEY,
            Exercise.EXERCISE_TYPE_WHEELCHAIR,
            Exercise.EXERCISE_TYPE_ROWING,
            Exercise.EXERCISE_TYPE_ROWING_MACHINE,
            Exercise.EXERCISE_TYPE_PADDLING,
            Exercise.EXERCISE_TYPE_SAILING,
            Exercise.EXERCISE_TYPE_SURFING,
            Exercise.EXERCISE_TYPE_SCUBA_DIVING,
            Exercise.EXERCISE_TYPE_SWIMMING_POOL,
            Exercise.EXERCISE_TYPE_SWIMMING_OPEN_WATER,
            Exercise.EXERCISE_TYPE_WATER_POLO,
            Exercise.EXERCISE_TYPE_PARAGLIDING,
            Exercise.EXERCISE_TYPE_SKIING,
            Exercise.EXERCISE_TYPE_SNOWBOARDING,
        )

    fun knows(type: Int): Boolean = codeFor(type, kmh = null) != null

    fun codeFor(type: Int, kmh: Double?): String? =
        when (type) {
            Exercise.EXERCISE_TYPE_RUNNING,
            Exercise.EXERCISE_TYPE_RUNNING_TREADMILL -> running(kmh)
            Exercise.EXERCISE_TYPE_WALKING -> walking(kmh)
            Exercise.EXERCISE_TYPE_BIKING -> cycling(kmh)
            else -> byType[type]
        }

    /** True, or null where the type does not say. */
    fun indoor(type: Int): Boolean? = true.takeIf { type in indoors }

    /** The limits sit between the table's grades: 8, 9.8, 11.3 and more than 13 km/h. */
    private fun running(kmh: Double?): String =
        when {
            kmh == null -> "running_9_8kmh"
            kmh < EASY_RUN -> "running_8kmh"
            kmh < STEADY_RUN -> "running_9_8kmh"
            kmh < FAST_RUN -> "running_11_3kmh"
            else -> "running_fast"
        }

    private fun walking(kmh: Double?): String =
        when {
            kmh == null -> "walking_moderate"
            kmh < STROLL -> "walking_slow"
            kmh < STEADY_WALK -> "walking_moderate"
            else -> "walking_brisk"
        }

    private fun cycling(kmh: Double?): String =
        when {
            kmh == null -> "cycling_moderate"
            kmh < EASY_RIDE -> "cycling_leisure"
            kmh < STEADY_RIDE -> "cycling_moderate"
            else -> "cycling_vigorous"
        }
}
