package com.fernandocorreia.khepri.core.common

import kotlinx.coroutines.flow.Flow

/**
 * Whether the account turned AI data sharing off, for screens outside the feature that asks the question: the Coach tab
 * then says AI is off, and Today hides the coach's orb.
 */
public interface AiSharing {
    /** False until the answer is known; only a "no" is true. */
    public val declined: Flow<Boolean>
}
