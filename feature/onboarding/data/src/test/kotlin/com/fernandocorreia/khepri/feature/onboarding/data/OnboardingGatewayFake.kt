package com.fernandocorreia.khepri.feature.onboarding.data

import com.fernandocorreia.khepri.core.common.OnboardingGateway
import com.fernandocorreia.khepri.core.model.AccountProfile

class OnboardingGatewayFake(var profile: AccountProfile? = AccountProfile("u1", "Alex")) : OnboardingGateway {
    override fun onboardingProfile(): AccountProfile? = profile

    override fun answersKept(userId: String): Boolean = false

    override suspend fun answersSaved(userId: String) = Unit

    override suspend fun onboardingDone(userId: String) = Unit
}
