package com.fernandocorreia.khepri.core.common

import kotlinx.coroutines.flow.Flow

/** "Hold to ask" beside the coach's orb, until the first hold on this device; it outlives every account, as iOS. */
public interface OrbHint {
    /** False while the flag is not read yet or cannot be: the orb alone is enough. Never throws. */
    public val shown: Flow<Boolean>

    /** The orb was held. Best effort; never throws. */
    public suspend fun held()
}
