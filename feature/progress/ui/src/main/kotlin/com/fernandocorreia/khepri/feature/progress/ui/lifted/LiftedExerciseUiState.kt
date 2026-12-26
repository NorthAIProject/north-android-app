package com.fernandocorreia.khepri.feature.progress.ui.lifted

import androidx.compose.runtime.Immutable
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftedExercise
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.ui.page.PageUiState

/** One exercise over a window; its answer is null when no set of it was logged there. */
@Immutable
data class LiftedExerciseUiState(
    val name: String,
    val page: PageUiState<LiftedExercise?> = PageUiState(),
    val units: StatsUnits = StatsUnits.Metric,
)
