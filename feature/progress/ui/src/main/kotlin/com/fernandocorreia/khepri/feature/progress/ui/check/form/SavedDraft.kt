package com.fernandocorreia.khepri.feature.progress.ui.check.form

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckDraft
import com.fernandocorreia.khepri.feature.progress.domain.model.Clarity
import com.fernandocorreia.khepri.feature.progress.domain.model.Measure
import java.time.LocalDate

private const val DATE = "check-date"
private const val CLARITY = "check-clarity"
private const val NOTES = "check-notes"

private fun key(measure: Measure) = "check-${measure.name}"

/** The numbers and the date as they were typed before the process ended. */
internal fun SavedStateHandle.draft(): CheckDraft =
    CheckDraft(
        measuredOn = get<String>(DATE)?.let(LocalDate::parse),
        typed = Measure.entries.mapNotNull { at -> get<String>(key(at))?.let { at to it } }.toMap(),
        assist = get<String>(CLARITY)?.let { CheckDraft.Assist(Clarity.valueOf(it), get<String>(NOTES).orEmpty()) },
    )

internal fun SavedStateHandle.keep(draft: CheckDraft) {
    set(DATE, draft.measuredOn?.toString())
    draft.typed.forEach { (measure, text) -> set(key(measure), text) }
    set(CLARITY, draft.assist?.clarity?.name)
    set(NOTES, draft.assist?.notes)
}
