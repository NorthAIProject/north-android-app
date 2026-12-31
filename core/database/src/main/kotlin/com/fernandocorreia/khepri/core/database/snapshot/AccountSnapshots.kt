package com.fernandocorreia.khepri.core.database.snapshot

import android.database.SQLException
import com.fernandocorreia.khepri.core.common.AccountScope
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import java.time.Clock
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.serialization.KSerializer

/**
 * One cached server response: its [key], the [serializer] of the response as stored, and [map] to the domain value. A
 * stored row this build cannot decode or map is treated as nothing stored.
 */
public class Snapshot<D, T>(public val key: String, public val serializer: KSerializer<D>, public val map: (D) -> T)

/**
 * Cache first, then refresh, for the signed-in account: what every cached repository is built on.
 *
 * Reading: the value on disk and the value held in memory, the newer one winning and memory on a tie, with the last
 * refresh failure for the key. Nothing while signed out.
 *
 * Refreshing: the account is captured before the call, the call runs on [AccountScope] so leaving the screen does not
 * cancel it, and the answer is written only while that account is still signed in, on disk inside the write transaction
 * and in memory under the lock [afterLogout] takes. A sign-out cancels it and the caller gets [AppError.SignedOut]. A
 * full or broken disk is [AppError.Storage], and the answer is held in memory so the screen still shows it until
 * sign-out or process death.
 */
@Singleton
public class AccountSnapshots
@Inject
constructor(
    private val cache: SnapshotCache,
    // A Provider: the session runs this cleaner, so injecting it directly would be a cycle.
    signedInState: Provider<SignedInState>,
    @AccountScope private val accountScope: CoroutineScope,
    private val clock: Clock,
) : SignOutCleaner {
    private val signedIn by lazy { signedInState.get() }

    /** Never held across a call. */
    private val lock = Any()
    private val errors = MutableStateFlow<Map<String, AppError>>(emptyMap())

    /** Mapped values by key; each key always holds the type its [Snapshot] maps to. */
    private val held = MutableStateFlow<Map<String, StoredValue<Any?>>>(emptyMap())

    /** The stored or held value of [snapshot]; [onRead] adjusts it each time it is read (a day stops being today). */
    @OptIn(ExperimentalCoroutinesApi::class)
    public fun <D, T> observe(snapshot: Snapshot<D, T>, onRead: (T) -> T = { it }): Flow<Cached<T>?> =
        signedIn.account
            .flatMapLatest { account ->
                if (account == null) {
                    flowOf(null)
                } else {
                    val disk =
                        cache.observe(account, snapshot.key, snapshot.serializer).map { it?.mapOrNull(snapshot.map) }
                    combine(disk, heldValue<T>(snapshot.key), errorFor(snapshot.key)) { stored, memory, error ->
                        listOfNotNull(memory, stored)
                            .maxByOrNull { it.fetchedAt }
                            ?.let {
                                Cached(onRead(it.value), it.fetchedAt, error)
                            }
                    }
                }
            }
            .distinctUntilChanged()

    /**
     * Fetches [snapshot] and stores the answer: on disk as [toDisk] gives it (null writes nothing to disk), pruned by
     * [prune], and in memory as well when [hold] (a value the disk copy leaves something out of). [fetch] maps the
     * answer once inside `apiCall`, so one this build cannot map is never stored.
     */
    public suspend fun <D, T> refresh(
        snapshot: Snapshot<D, T>,
        fetch: suspend () -> Outcome<D>,
        toDisk: (D) -> D? = { it },
        prune: Prune? = null,
        hold: Boolean = false,
    ): Outcome<Unit> {
        val account = signedIn.account.value ?: return Outcome.Err(AppError.SignedOut)
        val work = accountScope.async {
            when (val result = fetch()) {
                is Outcome.Ok -> store(account, snapshot, result.value, toDisk, prune, hold)
                is Outcome.Err -> result.also { recordError(account, snapshot.key, it.error) }
            }
        }
        return try {
            work.await()
        } catch (expected: CancellationException) {
            currentCoroutineContext().ensureActive()
            Outcome.Err(AppError.SignedOut)
        }
    }

    /**
     * Drops everything the signed-in account keeps under [prefix], on disk and in memory. A disk that is broken now may
     * still have it later. The caller sees to it that no [refresh] under it is running.
     */
    public suspend fun forget(prefix: String) {
        val account = signedIn.account.value ?: return
        write(account) {
            errors.update { all -> all.filterKeys { !it.startsWith(prefix) } }
            held.update { all -> all.filterKeys { !it.startsWith(prefix) } }
        }
        try {
            cache.deleteUnder(account, prefix)
        } catch (expected: SQLException) {
            return
        }
    }

    override suspend fun afterLogout(reason: SignOutReason) {
        synchronized(lock) {
            errors.value = emptyMap()
            held.value = emptyMap()
        }
    }

    private suspend fun <D, T> store(
        account: String,
        snapshot: Snapshot<D, T>,
        value: D,
        toDisk: (D) -> D?,
        prune: Prune?,
        hold: Boolean,
    ): Outcome<Unit> {
        val written =
            try {
                val disk = toDisk(value)
                disk == null ||
                    cache.putIf({ isCurrent(account) }, account, snapshot.key, disk, snapshot.serializer, prune)
            } catch (expected: SQLException) {
                remember(account, snapshot, value)
                recordError(account, snapshot.key, AppError.Storage)
                return Outcome.Err(AppError.Storage)
            }
        val kept = written && (!hold || remember(account, snapshot, value))
        return if (kept && recordError(account, snapshot.key, null)) Outcome.Ok(Unit)
        else Outcome.Err(AppError.SignedOut)
    }

    private fun <D, T> remember(account: String, snapshot: Snapshot<D, T>, value: D): Boolean {
        val mapped = StoredValue<Any?>(snapshot.map(value), clock.instant())
        return write(account) { held.update { it + (snapshot.key to mapped) } }
    }

    /** Records [error] for [key], or clears it when null. Returns whether it wrote. */
    private fun recordError(account: String, key: String, error: AppError?): Boolean =
        write(account) { errors.update { if (error == null) it - key else it + (key to error) } }

    private fun write(account: String, change: () -> Unit): Boolean =
        synchronized(lock) { isCurrent(account).also { if (it) change() } }

    private fun isCurrent(account: String) = signedIn.account.value == account

    private fun errorFor(key: String): Flow<AppError?> = errors.map { it[key] }.distinctUntilChanged()

    @Suppress("UNCHECKED_CAST") // Only remember() writes a key, always with its Snapshot's mapped type.
    private fun <T> heldValue(key: String): Flow<StoredValue<T>?> =
        held.map { it[key] as StoredValue<T>? }.distinctUntilChanged()
}

/** A stored value this build can no longer map is treated as nothing stored. */
private fun <D, T> StoredValue<D>.mapOrNull(map: (D) -> T): StoredValue<T>? =
    try {
        StoredValue(map(value), fetchedAt)
    } catch (@Suppress("TooGenericExceptionCaught") expected: RuntimeException) {
        null
    }
