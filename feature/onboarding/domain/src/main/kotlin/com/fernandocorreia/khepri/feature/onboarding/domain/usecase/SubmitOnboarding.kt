package com.fernandocorreia.khepri.feature.onboarding.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.OnboardingGateway
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardDraft
import com.fernandocorreia.khepri.feature.onboarding.domain.repository.OnboardingRepository
import javax.inject.Inject

/**
 * Sends the answers. On success the server has made the first goal and set the coaching style, so screens showing them
 * reload (an Onboarding that interrupted an open app has Today behind it), and the session remembers the account as
 * onboarded. Never retried; the server ignores a repeat from an onboarded account.
 */
class SubmitOnboarding
@Inject
constructor(
    private val repository: OnboardingRepository,
    private val bus: DataChangeBus,
    private val gateway: OnboardingGateway,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(userId: String, draft: WizardDraft): Outcome<Unit> = writes.run {
        repository.submit(draft).also {
            if (it is Outcome.Ok) {
                bus.changed(DataScope.Goals)
                bus.changed(DataScope.Profile)
                gateway.answersSaved(userId)
            }
        }
    }
}
