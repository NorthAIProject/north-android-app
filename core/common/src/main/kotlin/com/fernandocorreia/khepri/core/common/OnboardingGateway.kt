package com.fernandocorreia.khepri.core.common

import com.fernandocorreia.khepri.core.model.AccountProfile

/** How the onboarding wizard moves the session on without seeing `:core:session`. */
public interface OnboardingGateway {
    /** The account the server sent to onboarding, from the `/me` that did it; null in any other phase. */
    public fun onboardingProfile(): AccountProfile?

    /**
     * The server has the answers: the session remembers the account as onboarded, so a relaunch (offline included)
     * opens the tabs, as iOS does once `/me` says so. The phase stays `Onboarding` for the wizard's last steps.
     */
    public suspend fun answersSaved()

    /** The wizard's last step: the tabs open on the same account. Does nothing outside `Onboarding`. */
    public suspend fun onboardingDone()
}
