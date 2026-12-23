package com.fernandocorreia.khepri.core.common

import kotlinx.coroutines.flow.Flow

/** Whether the account reads weights in pounds. Kept on the phone, so it is known with no connection. */
public interface AccountUnits {
    /** Null until the server has said it once. */
    public val imperial: Flow<Boolean?>

    /** Asks the server again; a failure leaves what is known. */
    public suspend fun refresh()
}
