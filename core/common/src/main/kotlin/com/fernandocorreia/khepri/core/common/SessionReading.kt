package com.fernandocorreia.khepri.core.common

import kotlinx.coroutines.flow.Flow

/** What the app knows about who is signed in. */
public enum class SessionOutlook {
    /** The stored session is still being read, or the server asked about it. */
    Reading,

    /** There is one, and it cannot be used now: the phone's keys or the server did not answer. */
    Unavailable,
    SignedOut,

    /** Signed in, with the wizard still to be finished. */
    Onboarding,
    SignedIn,
}

/**
 * For what is drawn outside the app's own screens, as a widget is: [SignedInState.account] is null while the session is
 * being read, when it cannot be, and when there is none, and only the last of these is "sign in".
 */
public interface SessionReading {
    public val outlook: Flow<SessionOutlook>
}
