package com.fernandocorreia.khepri.feature.progress.ui.check.form

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckDraft
import com.fernandocorreia.khepri.feature.progress.domain.model.EquationProfile
import com.fernandocorreia.khepri.feature.progress.domain.model.Measure
import com.fernandocorreia.khepri.feature.progress.domain.model.PoseState
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import java.time.LocalDate

private const val DATE = "check-date"
private const val PROFILE = "check-profile"
private const val UNITS = "check-units"
private const val STEP = "check-step"
private const val STANDING = "check-standing"
private const val HIDE = "check-hide"
private const val KEEP = "check-keep"
private const val READING = "check-reading"
private const val READ_OF = "check-reading-of"

private fun key(measure: Measure) = "check-${measure.name}"

/** The numbers and the date as they were typed before the process ended. */
internal fun SavedStateHandle.draft(): CheckDraft =
    CheckDraft(
        measuredOn = get<String>(DATE)?.let(LocalDate::parse),
        typed = Measure.entries.mapNotNull { at -> get<String>(key(at))?.let { at to it } }.toMap(),
        profile = get<String>(PROFILE)?.let(EquationProfile::valueOf),
    )

internal fun SavedStateHandle.keep(draft: CheckDraft) {
    set(DATE, draft.measuredOn?.toString())
    set(PROFILE, draft.profile?.name)
    draft.typed.forEach { (measure, text) -> set(key(measure), text) }
}

/** The units the numbers were typed in, which the account may have changed since. */
internal var SavedStateHandle.units: StatsUnits?
    get() = get<String>(UNITS)?.let(StatsUnits::valueOf)
    set(units) = set(UNITS, units?.name)

internal var SavedStateHandle.step: FormStep
    get() = get<String>(STEP)?.let(FormStep::valueOf) ?: FormStep.Numbers
    set(step) = set(STEP, step.name)

internal var SavedStateHandle.choices: PhotoChoices
    get() {
        val unsaid = PhotoChoices()
        return PhotoChoices(
            pose = get<String>(STANDING)?.let(PoseState::valueOf) ?: unsaid.pose,
            hideFace = get(HIDE) ?: unsaid.hideFace,
            keep = get(KEEP) ?: unsaid.keep,
        )
    }
    set(choices) {
        set(STANDING, choices.pose.name)
        set(HIDE, choices.hideFace)
        set(KEEP, choices.keep)
    }

/** The [id] of a range that was read and not saved yet, and [of] what: anything else is read again. */
internal data class HeldReading(val id: String, val of: String)

internal var SavedStateHandle.reading: HeldReading?
    get() {
        val id = get<String>(READING)
        val of = get<String>(READ_OF)
        return if (id == null || of == null) null else HeldReading(id, of)
    }
    set(reading) {
        set(READING, reading?.id)
        set(READ_OF, reading?.of)
    }
