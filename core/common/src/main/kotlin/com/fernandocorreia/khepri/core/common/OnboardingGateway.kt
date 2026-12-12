package com.fernandocorreia.khepri.core.common

import com.fernandocorreia.khepri.core.model.AccountProfile

/**
 * How the onboarding wizard moves the session on without seeing `:core:session`. The two calls do nothing outside
 * `Onboarding` or for a [userId] that is not the session's (a call left over from a previous account).
 */
public interface OnboardingGateway {
    /** The account the server sent to onboarding, from that `/me`; null in any other phase and once sign-out begins. */
    public fun onboardingProfile(): AccountProfile?

    /**
     * Whether the server already has [userId]'s answers: true in `Onboarding` after [answersSaved], so a wizard opened
     * again in the same process resumes at the primers instead of asking again. False when the server sent the account
     * back, and in any other phase.
     */
    public fun answersKept(userId: String): Boolean

    /**
     * The server has the answers: the session remembers the account as onboarded, so a relaunch opens the tabs without
     * the primers, as iOS does when `/me` says onboarded; offline too, which iOS does not. The phase stays `Onboarding`
     * for the wizard's last steps.
     */
    public suspend fun answersSaved(userId: String)

    /** The wizard's last step: the account is remembered as onboarded and the tabs open on it. */
    public suspend fun onboardingDone(userId: String)
}
