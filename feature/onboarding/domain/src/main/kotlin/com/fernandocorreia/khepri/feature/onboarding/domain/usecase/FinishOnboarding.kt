package com.fernandocorreia.khepri.feature.onboarding.domain.usecase

import com.fernandocorreia.khepri.core.common.OnboardingGateway
import com.fernandocorreia.khepri.feature.onboarding.domain.repository.OnboardingRepository
import javax.inject.Inject

/** The wizard's last step: the draft goes, then the tabs open. */
class FinishOnboarding
@Inject
constructor(private val repository: OnboardingRepository, private val gateway: OnboardingGateway) {
    suspend operator fun invoke(userId: String) {
        repository.clearDraft(userId)
        gateway.onboardingDone(userId)
    }
}
