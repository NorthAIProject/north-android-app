package com.fernandocorreia.khepri.feature.progress.ui.check.result

import androidx.compose.ui.graphics.ImageBitmap
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressCheck
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.ui.check.PhotoGate

/** A check, and the one before it to measure it against. */
data class ShownCheck(val check: ProgressCheck, val older: ProgressCheck? = null)

/** [photos] are the check's own, by `mediaId`, while the [gate] is open. */
data class CheckResultUiState(
    val page: PageState<ShownCheck> = PageState(),
    val units: StatsUnits = StatsUnits.Metric,
    val photos: Map<String, ImageBitmap> = emptyMap(),
    val gate: PhotoGate = PhotoGate(),
    val isAsking: Boolean = false,
    val isDeleting: Boolean = false,
    val error: AppError? = null,
)

sealed interface CheckResultEvent {
    data object Refresh : CheckResultEvent

    data class Unlocked(val done: Boolean) : CheckResultEvent

    /** Opens the coach with [draft] written and not sent. */
    data class AskCoach(val draft: String) : CheckResultEvent

    data object OpenBodyAndGoal : CheckResultEvent

    /** Whether the question to delete the check is open. */
    data class AskToDelete(val open: Boolean) : CheckResultEvent

    data object Delete : CheckResultEvent

    data object Back : CheckResultEvent
}
