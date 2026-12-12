package com.fernandocorreia.khepri.core.testing

import com.fernandocorreia.khepri.core.common.AccountWrites
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Writes that run at once on the caller's thread, on an account scope no test cancels. */
public fun immediateAccountWrites(): AccountWrites =
    AccountWrites(CoroutineScope(SupervisorJob() + Dispatchers.Unconfined))
