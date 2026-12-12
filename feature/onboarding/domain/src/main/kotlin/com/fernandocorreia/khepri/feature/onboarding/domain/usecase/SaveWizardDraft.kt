package com.fernandocorreia.khepri.feature.onboarding.domain.usecase

import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardDraft
import com.fernandocorreia.khepri.feature.onboarding.domain.repository.OnboardingRepository
import javax.inject.Inject

class SaveWizardDraft @Inject constructor(private val repository: OnboardingRepository) {
    suspend operator fun invoke(userId: String, draft: WizardDraft): Unit = repository.saveDraft(userId, draft)
}
