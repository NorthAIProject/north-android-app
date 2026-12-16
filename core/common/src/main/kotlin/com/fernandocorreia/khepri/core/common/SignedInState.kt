package com.fernandocorreia.khepri.core.common

import kotlinx.coroutines.flow.StateFlow

/**
 * Who is signed in. Lets `:core:navigation` hold links, and tie saved stacks to an account, without `:core:session`.
 */
public interface SignedInState {
    /**
     * The signed-in user's id while the phase is SignedIn, and through a Locked or an Onboarding that interrupts it
     * (the Keystore cannot be read for now, or the server sent the account back to onboarding), so the account's stacks
     * and drafts are there afterwards. Null in every other phase, and in a Locked or Onboarding reached at launch.
     */
    public val account: StateFlow<String?>
}
