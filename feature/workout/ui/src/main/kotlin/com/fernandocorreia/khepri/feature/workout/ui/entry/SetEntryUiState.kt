package com.fernandocorreia.khepri.feature.workout.ui.entry

import androidx.compose.runtime.Immutable
import com.fernandocorreia.khepri.feature.workout.domain.model.LiftMath
import com.fernandocorreia.khepri.feature.workout.domain.model.PastSet
import com.fernandocorreia.khepri.feature.workout.domain.model.SetEntry
import com.fernandocorreia.khepri.feature.workout.domain.model.SetKind

/** The set in hand, as it is being entered. Weights are in the person's unit until it is logged. */
@Immutable
data class SetEntryUiState(
    val exerciseName: String = "",
    val setNumber: Int = 1,
    val imperial: Boolean = false,
    val kind: SetKind = SetKind.Work,
    /** What the buttons and the suggestion set. */
    val stepped: Double = 0.0,
    /** What was typed since, as typed; it counts instead of [stepped]. */
    val typed: String? = null,
    val isBodyweight: Boolean = false,
    val reps: Int = 1,
    /** Null when it is not said, and then nothing is sent. */
    val rir: Int? = null,
    /** Why it starts where it does, when that is the server's suggestion; already worded. */
    val suggestion: String? = null,
    val lastTime: List<PastSet> = emptyList(),
    val isLoaded: Boolean = false,
) {
    /** What is on the bar; null when what was typed is no weight. */
    val weight: Double?
        get() = if (typed == null) stepped else parseWeight(typed)

    val step: Double
        get() = if (imperial) STEP_LB else STEP_KG

    val isTooHeavy: Boolean
        get() = !isBodyweight && weight.let { it != null && LiftMath.kilograms(it, imperial) > LiftMath.MOST_KG }

    /** The set to log; null while the weight says nothing. */
    val entry: SetEntry?
        get() {
            val kg = if (isBodyweight) 0.0 else LiftMath.kilograms(weight ?: 0.0, imperial)
            val isWeightSaid = isBodyweight || (kg > 0 && !isTooHeavy)
            return if (isLoaded && isWeightSaid) SetEntry(kg, reps, kind, rir) else null
        }

    companion object {
        const val STEP_KG = 2.5
        const val STEP_LB = 5.0

        /** What the server takes. */
        val REPS = 1..100
    }
}

/** A weight typed with a point or a comma: "62.5", "62,5". */
internal fun parseWeight(typed: String): Double? =
    typed.trim().takeIf(DECIMAL::matches)?.replace(',', '.')?.toDoubleOrNull()

private val DECIMAL = Regex("""\d+([.,]\d*)?|[.,]\d+""")

sealed interface SetEntryEvent {
    data class Kind(val kind: SetKind) : SetEntryEvent

    data class Weight(val typed: String) : SetEntryEvent

    data class StepWeight(val up: Boolean) : SetEntryEvent

    data class Bodyweight(val on: Boolean) : SetEntryEvent

    data class Reps(val count: Int) : SetEntryEvent

    data class Reserve(val rir: Int?) : SetEntryEvent

    data object Log : SetEntryEvent

    data object Cancel : SetEntryEvent
}
