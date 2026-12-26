package com.fernandocorreia.khepri.feature.progress.ui.check.form

import androidx.compose.ui.graphics.ImageBitmap
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.FormSave
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckDraft
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckPhoto
import com.fernandocorreia.khepri.feature.progress.domain.model.Measure
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import java.time.LocalDate

/** What stands open over the form. */
sealed interface FormOverlay {
    data object Calendar : FormOverlay

    data class Source(val pose: Pose) : FormOverlay
}

/** What goes on, one at a time. */
enum class FormWork {
    Estimating,
    Saving,
}

/**
 * [last] are the newest photos of each pose so far, null until they are known; `lastFrames` show them, by `mediaId`.
 * [estimate] is what the last one did to the numbers.
 */
data class NewCheckUiState(
    val today: LocalDate,
    val draft: CheckDraft = CheckDraft(),
    val last: Map<Pose, CheckPhoto>? = null,
    val lastFrames: Map<String, ImageBitmap> = emptyMap(),
    val chosen: Chosen = Chosen(),
    val reader: PhotoReader? = null,
    val work: FormWork? = null,
    val estimate: CheckDraft.Applied? = null,
    val estimateError: AppError? = null,
    val error: AppError? = null,
    val overlay: FormOverlay? = null,
) {
    val date: LocalDate
        get() = draft.measuredOn ?: today

    /** Something was put in, which closing would lose. */
    val hasContent: Boolean
        get() = chosen.files.isNotEmpty() || draft.hasNumber

    /** Not to be lost to a swipe: a photo on its way counts too. */
    val isHeld: Boolean
        get() = hasContent || chosen.preparing.isNotEmpty() || work == FormWork.Saving

    private val isSettled: Boolean
        get() = work == null && chosen.preparing.isEmpty()

    val canEstimate: Boolean
        get() = isSettled && (Pose.Front in chosen.files || Pose.Side in chosen.files)

    val save: FormSave
        get() = FormSave(isSettled && hasContent && draft.invalid.isEmpty(), work == FormWork.Saving, error)
}

sealed interface NewCheckEvent {
    data class Show(val overlay: FormOverlay?) : NewCheckEvent

    data class PickPhoto(val pose: Pose) : NewCheckEvent

    data class TakePhoto(val pose: Pose) : NewCheckEvent

    data class RemovePhoto(val pose: Pose) : NewCheckEvent

    data class PhotoPicked(val uri: String) : NewCheckEvent

    data class CameraClosed(val taken: Boolean) : NewCheckEvent

    data object CameraMissing : NewCheckEvent

    data class Date(val date: LocalDate) : NewCheckEvent

    data class Type(val measure: Measure, val text: String) : NewCheckEvent

    /** Numbers are filled in with the language's [decimalMark]. */
    data class Estimate(val decimalMark: Char) : NewCheckEvent

    data object Save : NewCheckEvent

    data object Cancel : NewCheckEvent
}

sealed interface NewCheckEffect {
    data object OpenPhotos : NewCheckEffect

    data class OpenCamera(val uri: String) : NewCheckEffect
}
