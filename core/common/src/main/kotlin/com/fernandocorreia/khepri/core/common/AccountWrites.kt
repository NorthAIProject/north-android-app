package com.fernandocorreia.khepri.core.common

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Runs a write on [AccountScope], so a screen that goes away while it runs (a sheet swiped down during a save) does not
 * cancel it: the write finishes and announces its change, as iOS does when its sheet closes. A sign-out cancels it, and
 * a caller still running then gets [AppError.SignedOut], which screens show nothing for. Every write use case goes
 * through it.
 */
public class AccountWrites @Inject constructor(@AccountScope private val scope: CoroutineScope) {
    public suspend fun <T> run(write: suspend () -> Outcome<T>): Outcome<T> {
        val work = scope.async { write() }
        return try {
            work.await()
        } catch (expected: CancellationException) {
            currentCoroutineContext().ensureActive()
            Outcome.Err(AppError.SignedOut)
        }
    }
}
