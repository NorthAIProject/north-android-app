package com.fernandocorreia.khepri.feature.progress.ui.check

import androidx.compose.ui.graphics.ImageBitmap
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.progress.domain.model.Cadence
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressCheck
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressChecks

/** What stands open over the page. */
sealed interface CheckOverlay {
    data object Reminder : CheckOverlay

    data class Delete(val id: String) : CheckOverlay
}

/** Where on the page something was refused. */
sealed interface CheckPart {
    data object Reminder : CheckPart

    data object Comparison : CheckPart

    data class Check(val id: String) : CheckPart
}

data class CheckRefusal(val part: CheckPart, val error: AppError)

/** [reader] is who would compare the photos, if anyone. [photos] are the saved ones read so far, by `mediaId`. */
data class ProgressCheckUiState(
    val page: PageState<ProgressChecks> = PageState(),
    val reader: PhotoReader? = null,
    val photos: Map<String, ImageBitmap> = emptyMap(),
    val pending: Set<CheckPart> = emptySet(),
    val refusal: CheckRefusal? = null,
    val overlay: CheckOverlay? = null,
)

sealed interface ProgressCheckEvent {
    data object New : ProgressCheckEvent

    data object Compare : ProgressCheckEvent

    /** Null turns the reminder off. */
    data class Remind(val cadence: Cadence?) : ProgressCheckEvent

    data class Show(val overlay: CheckOverlay?) : ProgressCheckEvent

    data class Delete(val id: String) : ProgressCheckEvent

    /** [check] came on screen, so its photos are wanted. */
    data class Seen(val check: ProgressCheck) : ProgressCheckEvent

    data object Refresh : ProgressCheckEvent

    data object Back : ProgressCheckEvent
}
