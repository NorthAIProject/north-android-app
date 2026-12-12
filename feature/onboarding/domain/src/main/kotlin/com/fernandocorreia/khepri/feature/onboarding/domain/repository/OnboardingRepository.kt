package com.fernandocorreia.khepri.feature.onboarding.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardDraft

interface OnboardingRepository {
    /** The draft saved for [userId], or null when there is none or it cannot be read. */
    suspend fun draft(userId: String): WizardDraft?

    suspend fun saveDraft(userId: String, draft: WizardDraft)

    suspend fun clearDraft(userId: String)

    /** `POST /onboarding` with the draft's answers. A refused field comes back as `AppError.FieldValidation`. */
    suspend fun submit(draft: WizardDraft): Outcome<Unit>
}
