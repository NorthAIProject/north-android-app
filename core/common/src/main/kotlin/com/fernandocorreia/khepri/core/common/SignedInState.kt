package com.fernandocorreia.khepri.core.common

import kotlinx.coroutines.flow.StateFlow

/**
 * Who is signed in. Lets `:core:navigation` hold links, and tie saved stacks to an account, without `:core:session`.
 */
public interface SignedInState {
    /**
     * The signed-in user's id while the phase is SignedIn, and through a Locked that interrupts it (the session is
     * still there, the Keystore cannot be read for now), so the account's stacks and drafts are there after the unlock.
     * Null in every other phase.
     */
    public val account: StateFlow<String?>
}
