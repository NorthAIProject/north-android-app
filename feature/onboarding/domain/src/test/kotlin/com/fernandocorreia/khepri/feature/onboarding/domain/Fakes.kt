package com.fernandocorreia.khepri.feature.onboarding.domain

import com.fernandocorreia.khepri.core.common.OnboardingGateway
import com.fernandocorreia.khepri.core.model.AccountProfile
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardDraft
import com.fernandocorreia.khepri.feature.onboarding.domain.repository.OnboardingRepository

class FakeOnboardingRepository(var answer: Outcome<Unit> = Outcome.Ok(Unit)) : OnboardingRepository {
    val drafts = mutableMapOf<String, WizardDraft>()
    val submits = mutableListOf<WizardDraft>()
    val journal = mutableListOf<String>()

    override suspend fun draft(userId: String): WizardDraft? = drafts[userId]

    override suspend fun saveDraft(userId: String, draft: WizardDraft) {
        drafts[userId] = draft
    }

    override suspend fun clearDraft(userId: String) {
        journal += "clear:$userId"
        drafts.remove(userId)
    }

    override suspend fun submit(draft: WizardDraft): Outcome<Unit> {
        submits += draft
        return answer
    }
}

class FakeOnboardingGateway(
    var profile: AccountProfile? = AccountProfile("u1", "Alex"),
    val journal: MutableList<String> = mutableListOf(),
) : OnboardingGateway {
    override fun onboardingProfile(): AccountProfile? = profile

    override fun answersKept(userId: String): Boolean = "saved:$userId" in journal

    override suspend fun answersSaved(userId: String) {
        journal += "saved:$userId"
    }

    override suspend fun onboardingDone(userId: String) {
        journal += "done:$userId"
    }
}
