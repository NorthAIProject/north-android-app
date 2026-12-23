package com.fernandocorreia.khepri.feature.training.ui.root

import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.Staleness
import com.fernandocorreia.khepri.feature.training.domain.model.Training
import com.fernandocorreia.khepri.feature.training.domain.model.WeekSession

/** [training] with no plan is the empty tab. [stale] is set when the last refresh failed over what is shown. */
data class TrainingUiState(val training: Loadable<Training> = Loadable.Loading, val stale: Staleness? = null)

sealed interface TrainingEvent {
    /** Pulled down, or Try Again. */
    data object Refresh : TrainingEvent

    /** The tab is on screen again, perhaps after a workout the server has counted. */
    data object Reload : TrainingEvent

    /** The tab is no longer on screen: a next session still being looked for is not opened over what is. */
    data object Left : TrainingEvent

    data class OpenDay(val index: Int) : TrainingEvent

    data class OpenSession(val session: WeekSession) : TrainingEvent

    /** Opens the session to train next, once it is known, and its workout too when [start]. */
    data class OpenNext(val start: Boolean) : TrainingEvent

    data class Follow(val planId: String) : TrainingEvent

    data object EditWeek : TrainingEvent

    data object NewPlan : TrainingEvent

    data object ImportPlan : TrainingEvent

    data object OpenLibrary : TrainingEvent

    data object OpenMuscles : TrainingEvent

    data object OpenHistory : TrainingEvent
}
