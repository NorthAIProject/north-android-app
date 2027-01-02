package com.fernandocorreia.khepri.feature.progress.ui.check.form

import androidx.compose.ui.graphics.ImageBitmap
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.domain.model.AgeGate
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckDraft
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckPerson
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckPhoto
import com.fernandocorreia.khepri.feature.progress.domain.model.EquationProfile
import com.fernandocorreia.khepri.feature.progress.domain.model.LiveFigures
import com.fernandocorreia.khepri.feature.progress.domain.model.Measure
import com.fernandocorreia.khepri.feature.progress.domain.model.NumberProblem
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.model.PoseState
import com.fernandocorreia.khepri.feature.progress.domain.model.ReadingAnswer
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.domain.model.liveFigures
import com.fernandocorreia.khepri.feature.progress.domain.photo.MaskedPhoto
import com.fernandocorreia.khepri.feature.progress.ui.check.PhotoGate
import java.time.LocalDate

/** Numbers first, then photos. */
enum class FormStep {
    Numbers,
    Photos,
}

/** What stands open over the form. */
sealed interface FormOverlay {
    data object Calendar : FormOverlay

    data object Equation : FormOverlay

    data class Source(val pose: Pose) : FormOverlay

    /** Whether to close the form and lose what is in it. */
    data object Discard : FormOverlay
}

/** What goes on, one at a time. */
enum class FormWork {
    Reading,
    Saving,
}

/** What is saved with the numbers. */
enum class Finish {
    /** The photos are read first, and the range saved. */
    WithEstimate,

    /** The photos are kept to compare later, and nobody reads them. */
    WithPhotos,
    NumbersOnly,
}

/** What the person said about all the photos of a check. Keeping them is asked every time, and is a no until then. */
data class PhotoChoices(
    val pose: PoseState = PoseState.Relaxed,
    val hideFace: Boolean = true,
    val keep: Boolean = false,
)

/** What is wrong with one number. */
sealed interface FieldProblem {
    data class Typed(val problem: NumberProblem) : FieldProblem

    /** In the server's words, already in the person's language. */
    data class Said(val message: String) : FieldProblem
}

/** Why the last thing asked for did not happen. */
sealed interface FormProblem {
    data class Failed(val error: AppError) : FormProblem

    data object ReadFailed : FormProblem

    /** Photos are only read for today, and the check has another date. */
    data object ReadToday : FormProblem

    data class Refused(val answer: ReadingAnswer.Refused) : FormProblem
}

/**
 * The form. [units] are null until the account's are known, and no number is asked for before; [hasNoUnits] says that
 * nobody could tell them. [person] is null while nothing is known of them. [reader] is null while it is asked who could
 * read photos. [last] are the newest photos of each pose so far, null until they are known; [lastFrames] show them, by
 * `mediaId`, while the [gate] is open.
 */
data class NewCheckUiState(
    val today: LocalDate,
    val step: FormStep = FormStep.Numbers,
    val draft: CheckDraft = CheckDraft(),
    val units: StatsUnits? = null,
    val person: CheckPerson? = null,
    val isMoreOpen: Boolean = false,
    val fields: Map<Measure, FieldProblem> = emptyMap(),
    val dateProblem: String? = null,
    val reader: Outcome<PhotoReader?>? = null,
    val isSharingOff: Boolean = false,
    val choices: PhotoChoices = PhotoChoices(),
    val last: Map<Pose, CheckPhoto>? = null,
    val lastFrames: Map<String, ImageBitmap> = emptyMap(),
    val gate: PhotoGate = PhotoGate(),
    val chosen: Chosen = Chosen(),
    val masks: Map<Pose, MaskedFrame> = emptyMap(),
    val work: FormWork? = null,
    val problem: FormProblem? = null,
    val overlay: FormOverlay? = null,
    val hasNoUnits: Boolean = false,
) {
    val date: LocalDate
        get() = draft.measuredOn ?: today

    /** The line under the numbers; the saved result is the server's. Without a known age there is no body fat in it. */
    val live: LiveFigures
        get() {
            val numbers = units?.let(draft::read)?.values.orEmpty()
            return liveFigures(numbers, draft.profile, person ?: CheckPerson(ageGate = AgeGate.BirthDate))
        }

    /** Who could read the photos of an adult, whether or not the person lets them. */
    private val offered: PhotoReader?
        get() = (reader as? Outcome.Ok)?.value?.takeIf { it.readsBodyFat && person != null && person.ageGate == null }

    /** Who reads the photos when asked to; null where they are only kept. */
    val reading: PhotoReader?
        get() = offered?.takeUnless { isSharingOff }

    /** Photos could be read had the person not turned AI data sharing off. */
    val needsSharing: Boolean
        get() = offered != null && isSharingOff

    /** Where nobody reads them, keeping is all a photo is for. Until that is known none is kept. */
    val isKeeping: Boolean
        get() = if (reading == null) reader is Outcome.Ok else choices.keep

    /** Something was put in, which closing would lose. */
    val hasContent: Boolean
        get() = chosen.files.isNotEmpty() || draft.hasText

    /** Closing would lose something, and a photo on its way counts too. */
    val isFilled: Boolean
        get() = hasContent || chosen.preparing.isNotEmpty()

    /** Not to be lost to a swipe. Back goes to the numbers first. */
    val isHeld: Boolean
        get() = isFilled || work != null || step == FormStep.Photos

    /** The chosen photos as they would be sent now. */
    val toSend: Map<Pose, MaskedPhoto>
        get() =
            chosen.files
                .mapNotNull { (pose, file) ->
                    masks[pose]?.place?.let { pose to MaskedPhoto(file, it.box.takeIf { choices.hideFace }) }
                }
                .toMap()

    /** Nothing is sent before it is known what the numbers were typed in. */
    private val isReady: Boolean
        get() = work == null && units != null

    /** Every photo is ready and seen just as it will be sent. */
    private val isSettled: Boolean
        get() =
            isReady &&
                chosen.preparing.isEmpty() &&
                chosen.files.keys.all { pose -> masks[pose]?.shows(toSend[pose]) == true }

    fun can(finish: Finish): Boolean =
        when (finish) {
            Finish.WithEstimate ->
                isSettled && reading != null && (Pose.Front in chosen.files || Pose.Side in chosen.files)
            Finish.WithPhotos -> isSettled && hasContent && isKeeping
            Finish.NumbersOnly -> isReady && draft.hasText
        }
}

sealed interface NewCheckEvent {
    data class Show(val overlay: FormOverlay?) : NewCheckEvent

    data class Go(val step: FormStep) : NewCheckEvent

    data class Date(val date: LocalDate) : NewCheckEvent

    data class Type(val measure: Measure, val text: String) : NewCheckEvent

    data class Equation(val profile: EquationProfile) : NewCheckEvent

    data class More(val open: Boolean) : NewCheckEvent

    /** Something about the photos. */
    sealed interface OnPhotos : NewCheckEvent

    data class PickPhoto(val pose: Pose) : OnPhotos

    data class TakePhoto(val pose: Pose) : OnPhotos

    data class RemovePhoto(val pose: Pose) : OnPhotos

    data class PhotoPicked(val uri: String) : OnPhotos

    data class CameraClosed(val taken: Boolean) : OnPhotos

    data object CameraMissing : OnPhotos

    /** In parts of the photo's sides. */
    data class MoveBox(val pose: Pose, val dx: Double, val dy: Double) : OnPhotos

    data class SizeBox(val pose: Pose, val factor: Double) : OnPhotos

    data class Choose(val choices: PhotoChoices) : NewCheckEvent

    /** Refused photos go, for new ones. */
    data object Retake : OnPhotos

    /** Asks again who could read the photos. */
    data object AskReader : NewCheckEvent

    /** Asks again for the account's units, and for the rest with them. */
    data object AskUnits : NewCheckEvent

    /** The person proved who they are, or did not, to see the last photos. */
    data class Unlocked(val done: Boolean) : NewCheckEvent

    data class Save(val finish: Finish) : NewCheckEvent

    data object OpenBodyAndGoal : NewCheckEvent

    data object OpenSharing : NewCheckEvent

    /** Stops a reading, goes back to the numbers, or closes the form, which asks first when something would be lost. */
    data object Back : NewCheckEvent

    /** Closes the form from either step, and asks first as [Back] does. */
    data object Cancel : NewCheckEvent

    /** Closes the form with what is in it. */
    data object Discard : NewCheckEvent
}

sealed interface NewCheckEffect {
    data object OpenPhotos : NewCheckEffect

    data class OpenCamera(val uri: String) : NewCheckEffect
}
