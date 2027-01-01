package com.fernandocorreia.khepri.feature.progress.ui.check.form

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckPerson
import com.fernandocorreia.khepri.feature.progress.domain.model.NewCheck
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.model.ReadingAnswer
import com.fernandocorreia.khepri.feature.progress.domain.model.ReadingSetup
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.domain.model.setup
import com.fernandocorreia.khepri.feature.progress.domain.photo.MaskedPhoto
import com.fernandocorreia.khepri.feature.progress.domain.usecase.ReadBodyFat
import com.fernandocorreia.khepri.feature.progress.domain.usecase.SaveProgressCheck
import javax.inject.Inject

/** How a check that was sent ended. */
internal sealed interface Sent {
    data class Saved(val id: String) : Sent

    /** Null when there is nothing to say: the account signed out. */
    data class Failed(val problem: FormProblem?) : Sent

    /** Something in the form, which the server named. */
    data class Invalid(val error: AppError.FieldValidation) : Sent
}

/** The two calls that end the form. */
class SendCheck @Inject constructor(val read: ReadBodyFat, val save: SaveProgressCheck)

/**
 * Has the photos read when asked to, then saves. A range that was read and not saved yet is used again for as long as
 * nothing it was read from changes: a save that failed never has the photos read, and counted, twice.
 */
internal class CheckSender(private val send: SendCheck, private val saved: SavedStateHandle) {
    /** [onSaving] is called once nothing more can be stopped. */
    suspend fun send(form: NewCheckUiState, finish: Finish, onSaving: () -> Unit): Sent {
        if (finish != Finish.WithEstimate) return save(form, finish, readingId = null, onSaving)
        return if (form.date != form.today) Sent.Failed(FormProblem.ReadToday) else readAndSave(form, onSaving)
    }

    private suspend fun readAndSave(form: NewCheckUiState, onSaving: () -> Unit): Sent {
        val setup = form.numbers.setup(form.draft.profile, form.choices.pose, form.person ?: CheckPerson())
        val of = describe(setup, form.toSend)
        val known = saved.reading?.takeIf { it.of == of }?.let { Outcome.Ok(ReadingAnswer.Read(it.id)) }
        return when (val answer = known ?: send.read(setup, form.toSend)) {
            is Outcome.Err -> answer.error.afterReading()
            is Outcome.Ok ->
                when (val read = answer.value) {
                    is ReadingAnswer.Refused -> Sent.Failed(FormProblem.Refused(read))
                    is ReadingAnswer.Read -> {
                        saved.reading = HeldReading(read.id, of)
                        save(form, Finish.WithEstimate, read.id, onSaving)
                    }
                }
        }
    }

    private suspend fun save(form: NewCheckUiState, finish: Finish, readingId: String?, onSaving: () -> Unit): Sent {
        onSaving()
        val keep = if (finish != Finish.NumbersOnly && form.isKeeping) form.toSend else emptyMap()
        val check =
            NewCheck(
                measuredOn = form.draft.measuredOn,
                values = form.numbers.values,
                profile = form.draft.profile,
                pose = form.choices.pose.takeIf { keep.isNotEmpty() || readingId != null },
                readingId = readingId,
            )
        return when (val answer = send.save(check, keep, form.chosen.files.values)) {
            is Outcome.Ok -> Sent.Saved(answer.value)
            is Outcome.Err -> {
                // Used already, or too old: the next try reads the photos again.
                val error = answer.error
                if (error is AppError.FieldValidation && READING_ID in error.fields) saved.reading = null
                if (error is AppError.FieldValidation) Sent.Invalid(error)
                else Sent.Failed(error.shown()?.let(FormProblem::Failed))
            }
        }
    }

    private companion object {
        const val READING_ID = "photo_estimate_id"
    }
}

/** What was typed, in metric. */
internal val NewCheckUiState.numbers
    get() = draft.read(units ?: StatsUnits.Metric)

private const val TOO_MANY = 429

/** What the person can do something about is said as it is; the rest is that the photos could not be read. */
private fun AppError.afterReading(): Sent =
    when {
        this is AppError.SignedOut -> Sent.Failed(null)
        this is AppError.FieldValidation -> Sent.Invalid(this)
        this is AppError.Network || this is AppError.Refused || (this is AppError.Server && status == TOO_MANY) ->
            Sent.Failed(FormProblem.Failed(this))
        else -> Sent.Failed(FormProblem.ReadFailed)
    }

/** Everything a reading depends on. A file is known by its address: its size is not, after the process ended. */
private fun describe(setup: ReadingSetup, photos: Map<Pose, MaskedPhoto>): String =
    (listOf(setup.toString()) +
            Pose.entries.mapNotNull { pose -> photos[pose]?.let { "$pose ${it.file.uri} ${it.hidden}" } })
        .joinToString("\n")
