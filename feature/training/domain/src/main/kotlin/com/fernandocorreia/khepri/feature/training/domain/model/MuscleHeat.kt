package com.fernandocorreia.khepri.feature.training.domain.model

import java.time.LocalDate

/** How hard the last [days] worked each muscle, hottest first. */
data class MuscleHeat(val days: Int, val muscles: List<TrainedMuscle>)

/** [intensity] goes from 0 to 1; [id] is the body map's, which the library also filters by. */
data class TrainedMuscle(val id: String, val intensity: Double, val lastTrainedOn: LocalDate? = null)
