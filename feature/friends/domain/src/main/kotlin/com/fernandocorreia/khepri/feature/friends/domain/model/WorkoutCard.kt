package com.fernandocorreia.khepri.feature.friends.domain.model

import java.time.Instant
import kotlin.math.roundToInt

/** One finished workout as others see it. In a list it has its two biggest exercises; opened, all of them. */
data class WorkoutCard(
    val id: String,
    val name: String,
    val endedAt: Instant,
    val seconds: Int,
    val sets: Int,
    val volumeKg: Double,
    val meters: Double?,
    /** Personal records set in it, named in [exercises] or not. */
    val records: Int,
    val exercises: List<CardExercise>,
) {
    val minutes: Int
        get() = (seconds / SECONDS_PER_MINUTE).roundToInt()

    /** The movements a card names. */
    val top: List<CardExercise>
        get() = exercises.take(TOP)

    /** The exercises where this workout set a record, in card order. */
    val recordNames: List<String>
        get() = exercises.filter { it.isRecord }.map { it.name }

    /** Records counted but not named: one on the third exercise or later. */
    val unnamedRecords: Int
        get() = (records - recordNames.size).coerceAtLeast(0)

    private companion object {
        const val SECONDS_PER_MINUTE = 60.0
        const val TOP = 2
    }
}

/** [best] is the heaviest set in the server's words, with a point for the decimal mark: "22.5 kg × 8". */
data class CardExercise(
    val name: String,
    val sets: Int,
    val volumeKg: Double,
    val best: String?,
    val isRecord: Boolean,
)

/** Twenty workouts or fewer, newest first. [before] asks for the next ones, null at the end. */
data class WorkoutPage(val cards: List<WorkoutCard>, val before: Instant?, val shared: Boolean)
