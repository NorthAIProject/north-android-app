package com.fernandocorreia.khepri.feature.progress.ui.check

import androidx.compose.ui.graphics.ImageBitmap
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.progress.domain.model.Cadence
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressCheck
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressChecks
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits

/** What stands open over the page. */
sealed interface CheckOverlay {
    data object Reminder : CheckOverlay

    data class Delete(val id: String) : CheckOverlay

    /** Whether to delete every kept photo. */
    data object Wipe : CheckOverlay
}

/** Where on the page something was refused. */
sealed interface CheckPart {
    data object Reminder : CheckPart

    data object Comparison : CheckPart

    data class Check(val id: String) : CheckPart

    /** Every kept photo at once. */
    data object Photos : CheckPart
}

data class CheckRefusal(val part: CheckPart, val error: AppError)

/**
 * [reader] is who would compare the photos, if anyone. [photos] are the saved ones read so far, by `mediaId`, while the
 * [gate] is open.
 */
data class ProgressCheckUiState(
    val page: PageState<ProgressChecks> = PageState(),
    val reader: PhotoReader? = null,
    val photos: Map<String, ImageBitmap> = emptyMap(),
    val gate: PhotoGate = PhotoGate(),
    val units: StatsUnits = StatsUnits.Metric,
    val pending: Set<CheckPart> = emptySet(),
    val refusal: CheckRefusal? = null,
    val overlay: CheckOverlay? = null,
)

sealed interface ProgressCheckEvent {
    data object New : ProgressCheckEvent

    data class Open(val id: String) : ProgressCheckEvent

    data object Trends : ProgressCheckEvent

    data object Compare : ProgressCheckEvent

    /** Null turns the reminder off. */
    data class Remind(val cadence: Cadence?) : ProgressCheckEvent

    data class Show(val overlay: CheckOverlay?) : ProgressCheckEvent

    data class Delete(val id: String) : ProgressCheckEvent

    /** [check] came on screen, so its photos are wanted. */
    data class Seen(val check: ProgressCheck) : ProgressCheckEvent

    /** The person proved who they are, or did not, to see the photos. */
    data class Unlocked(val done: Boolean) : ProgressCheckEvent

    data class SwitchLock(val on: Boolean) : ProgressCheckEvent

    /** Every kept photo goes; the numbers stay. */
    data object Wipe : ProgressCheckEvent

    data object Refresh : ProgressCheckEvent

    data object Back : ProgressCheckEvent
}

/** What the person is asked to prove who they are for. */
enum class UnlockFor {
    Showing,
    SwitchingOff,
}
