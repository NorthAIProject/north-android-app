package com.fernandocorreia.khepri.core.database.workout

import androidx.room3.withWriteTransaction
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.database.KhepriDatabase
import java.time.Instant
import javax.inject.Inject
import javax.inject.Provider

/**
 * The signed-in account's workout under way, and the sessions it still has to end. Nothing is written for an account
 * that has signed out. Everything here throws `SQLException` when the disk is full or broken.
 */
public class WorkoutSnapshots
@Inject
constructor(
    private val database: KhepriDatabase,
    // A Provider: a sign-out cleaner reaches this class, so injecting it directly would be a cycle.
    private val signedInState: Provider<SignedInState>,
) {
    private val dao = database.workouts()
    private val sessions = database.sessionsToEnd()

    /** What the account left under way. A workout another account left here is dropped. */
    public suspend fun read(): WorkoutSnapshot? {
        val account = account() ?: return null
        dao.deleteOthers(account)
        return dao.read(account)
    }

    /** Writes what [make] gives for the signed-in account's id. */
    public suspend fun write(make: (String) -> WorkoutSnapshot) {
        val snapshot = account()?.let(make) ?: return
        database.withWriteTransaction { if (account() == snapshot.accountId) dao.put(snapshot) }
    }

    public suspend fun clear() {
        account()?.let { dao.delete(it) }
    }

    /** What the account has to end, oldest first. Another account's are dropped. */
    public suspend fun toEnd(): List<SessionToEnd> {
        val account = account() ?: return emptyList()
        sessions.deleteOthers(account)
        return sessions.read(account)
    }

    /** Writes what [make] gives for the signed-in account's id. */
    public suspend fun oweEnd(make: (String) -> SessionToEnd) {
        val session = account()?.let(make) ?: return
        database.withWriteTransaction { if (account() == session.accountId) sessions.put(session) }
    }

    public suspend fun ended(startedAt: Instant): Unit = sessions.delete(startedAt)

    private fun account() = signedInState.get().account.value
}
