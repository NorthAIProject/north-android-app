package com.fernandocorreia.khepri.feature.onboarding.ui.wizard

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardDraft
import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardStep

data class WizardUiState(
    /** False until the draft is read: the screen draws its background only, so a resumed step is the first frame. */
    val loaded: Boolean = false,
    val draft: WizardDraft = WizardDraft(),
    /** The welcome's name; null when the account has none. */
    val displayName: String? = null,
    val working: Boolean = false,
    /** The system's question about health data or notifications is open: Continue waits for its answer, as iOS's. */
    val asking: Boolean = false,
    /** The server's message per refused field, by its key (`focus_areas`, `coaching_style`, `goal_title`). */
    val fieldErrors: Map<String, String> = emptyMap(),
    /** A failed submit with no field to point at. */
    val submitError: AppError? = null,
) {
    val step: WizardStep
        get() = draft.step

    val canContinue: Boolean
        get() = loaded && !working && !asking && draft.canContinue

    val canGoBack: Boolean
        get() = loaded && !working && draft.previous != null

    val progress: Float
        get() = (draft.step.ordinal + 1).toFloat() / WizardStep.entries.size
}
