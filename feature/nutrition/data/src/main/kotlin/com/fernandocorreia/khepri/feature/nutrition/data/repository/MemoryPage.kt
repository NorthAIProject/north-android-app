package com.fernandocorreia.khepri.feature.nutrition.data.repository

import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.database.snapshot.AccountSnapshots
import com.fernandocorreia.khepri.core.database.snapshot.Snapshot
import com.fernandocorreia.khepri.core.model.Outcome
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.Flow

/**
 * One answer of the server's, kept in memory only: food, plans and measurements are never written to disk. A write
 * [shows][show] the answer it got, and a [read] that began before it asks again instead of bringing the old one back.
 * [show] keeps for the account signed in when it is called, so a write runs on the account's scope (`AccountWrites`),
 * which a sign-out cancels.
 */
internal class MemoryPage<D : Any, T>(private val snapshots: AccountSnapshots, private val snapshot: Snapshot<D, T>) {
    // Not the account's: it only counts writes.
    private val writes = AtomicInteger()

    fun observe(): Flow<Cached<T>?> = snapshots.observe(snapshot)

    suspend fun read(ask: suspend () -> Outcome<D>): Outcome<Unit> = keep {
        var before: Int
        var answer: Outcome<D>
        do {
            before = writes.get()
            answer = ask()
        } while (answer is Outcome.Ok && writes.get() != before)
        answer
    }

    suspend fun show(answer: D) {
        changed()
        keep { Outcome.Ok(answer) }
    }

    /** The server's copy is newer than any read still on its way. */
    fun changed() {
        writes.incrementAndGet()
    }

    private suspend fun keep(answer: suspend () -> Outcome<D>) =
        snapshots.refresh(snapshot, fetch = answer, toDisk = { null }, hold = true)
}
