package com.fernandocorreia.khepri.feature.onboarding.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.OnboardingApi
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.onboarding.data.local.WizardDraftStore
import com.fernandocorreia.khepri.feature.onboarding.data.remote.toRequest
import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardDraft
import com.fernandocorreia.khepri.feature.onboarding.domain.repository.OnboardingRepository
import javax.inject.Inject

internal class OnboardingRepositoryImpl
@Inject
constructor(private val api: OnboardingApi, private val drafts: WizardDraftStore) : OnboardingRepository {
    override suspend fun draft(userId: String): WizardDraft? = drafts.read(userId)

    override suspend fun saveDraft(userId: String, draft: WizardDraft) = drafts.write(userId, draft)

    override suspend fun clearDraft(userId: String) = drafts.clear(userId)

    override suspend fun submit(draft: WizardDraft): Outcome<Unit> =
        apiCall(map = {}) { api.completeOnboarding(draft.toRequest()) }
}
