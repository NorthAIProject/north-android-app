package com.fernandocorreia.khepri.core.database

import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.common.SignOutReason
import javax.inject.Inject

/**
 * Empties the database at sign-out: it holds only account data. A workout under way outlives a sign-out the person did
 * not ask for (a rejected token), and waits for the same account; another account signing in drops it.
 */
public class DatabaseCleaner @Inject constructor(private val database: KhepriDatabase) : SignOutCleaner {
    override suspend fun afterLogout(reason: SignOutReason) {
        when (reason) {
            SignOutReason.Explicit -> database.clearAllTables()
            SignOutReason.Unauthorized -> database.snapshots().clearAll()
        }
    }
}
