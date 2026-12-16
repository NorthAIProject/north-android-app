package com.fernandocorreia.khepri.feature.coach.ui.decisions

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionDraft
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionHeld

/** A half-written decision survives process death; a save in flight does not. Keys start with [prefix]. */
internal fun SavedStateHandle.keep(prefix: String, form: DecisionForm?) {
    set("$prefix-open", form != null)
    set("$prefix-title", form?.draft?.title)
    set("$prefix-options", form?.draft?.options)
    set("$prefix-rationale", form?.draft?.rationale)
    set("$prefix-outcome", form?.draft?.outcome)
    set("$prefix-held", form?.draft?.held?.name)
}

internal fun SavedStateHandle.form(prefix: String): DecisionForm? =
    if (get<Boolean>("$prefix-open") == true) {
        DecisionForm(
            DecisionDraft(
                title = get<String>("$prefix-title").orEmpty(),
                options = get<String>("$prefix-options").orEmpty(),
                rationale = get<String>("$prefix-rationale").orEmpty(),
                outcome = get<String>("$prefix-outcome").orEmpty(),
                held =
                    get<String>("$prefix-held")?.let { name -> DecisionHeld.entries.firstOrNull { it.name == name } },
            )
        )
    } else {
        null
    }
