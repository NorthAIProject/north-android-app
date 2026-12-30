package com.fernandocorreia.khepri.core.health.sync

import com.fernandocorreia.khepri.core.common.AccountScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.HealthSyncEnd
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.health.read.reading
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first

/** One sync at a time, whoever asks: a person, the app coming forward, or the system in the background. */
@Singleton
internal class SyncRuns
@Inject
constructor(
    private val transfer: HealthTransfer,
    private val store: HealthSyncStore,
    private val signedIn: SignedInState,
    private val bus: DataChangeBus,
    @AccountScope private val scope: CoroutineScope,
) {
    /** One sync under way. [announce] once any of its callers is a person waiting for it. */
    private class Run(val account: String, var announce: Boolean) {
        lateinit var work: Deferred<Outcome<HealthSyncEnd>>
    }

    private val lock = Any()

    @Suppress("AccountStateNeedsCleaner") // Joined only by its own account, and it ends with the account's scope.
    private var running: Run? = null

    /** How many callers are halting it now. */
    @Suppress("AccountStateNeedsCleaner") // Back to where it was when each caller is done.
    private var halts = 0

    /** [start], and its end. `Off` when none could begin. */
    suspend fun sync(announce: Boolean = false, inBackground: Boolean = false): Outcome<HealthSyncEnd> {
        val work = start(announce, inBackground) ?: return Outcome.Ok(HealthSyncEnd.Off)
        return try {
            work.await()
        } catch (expected: CancellationException) {
            currentCoroutineContext().ensureActive()
            // Signed out, or switched off meanwhile: nothing to say on either.
            Outcome.Err(AppError.SignedOut)
        }
    }

    /**
     * The sync for the account signed in: the one under way, or a new one. None signed out or while it is halted. A new
     * one that is not [inBackground] ends at once unless the app is in front.
     */
    fun start(announce: Boolean = false, inBackground: Boolean = false): Deferred<Outcome<HealthSyncEnd>>? {
        val account = signedIn.account.value
        return synchronized(lock) {
            val current = running?.takeIf { it.account == account && it.work.isActive }
            when {
                account == null || halts > 0 -> null
                current != null -> current.also { it.announce = it.announce || announce }.work
                else -> {
                    val run = Run(account, announce)
                    run.work =
                        scope.async(start = CoroutineStart.LAZY) {
                            val isFirst = store.record(account).first().last == null
                            val end = reading {
                                transfer.run(account, inBackground) { synchronized(lock) { halts > 0 } }
                            }
                            // After this a new caller begins a new sync, so nobody joins one that will not announce for
                            // them. The first one is always announced: the screens loaded before it had sent anything.
                            val isAnnounced =
                                synchronized(lock) {
                                    if (running === run) running = null
                                    run.announce || isFirst
                                }
                            if (isAnnounced && end == Outcome.Ok(HealthSyncEnd.Done)) bus.synced()
                            end
                        }
                    running = run
                    // Started before the lock is let go: not yet active, it would not be found, nor could be stopped.
                    run.work.also { it.start() }
                }
            }
        }
    }

    /** Runs [change] while no sync begins, and one under way sends no further batch. */
    suspend fun halted(change: suspend (account: String, under: Job?) -> Outcome<Unit>): Outcome<Unit> {
        val account = signedIn.account.value ?: return Outcome.Err(AppError.SignedOut)
        val under =
            synchronized(lock) {
                halts++
                running?.work
            }
        return try {
            change(account, under)
        } finally {
            synchronized(lock) { halts-- }
        }
    }
}

private fun DataChangeBus.synced() {
    changed(DataScope.Day)
    changed(DataScope.Training)
}
