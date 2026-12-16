package com.fernandocorreia.khepri.feature.onboarding.domain.usecase

import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardDraft
import com.fernandocorreia.khepri.feature.onboarding.domain.repository.OnboardingRepository
import javax.inject.Inject

class LoadWizardDraft @Inject constructor(private val repository: OnboardingRepository) {
    suspend operator fun invoke(userId: String): WizardDraft? = repository.draft(userId)
}
