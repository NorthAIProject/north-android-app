package com.fernandocorreia.khepri.core.health.sync

import com.fernandocorreia.khepri.core.common.AccountScope
import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.HealthAccess
import com.fernandocorreia.khepri.core.common.HealthAvailability
import com.fernandocorreia.khepri.core.common.HealthConnection
import com.fernandocorreia.khepri.core.common.HealthLink
import com.fernandocorreia.khepri.core.common.HealthSyncEnd
import com.fernandocorreia.khepri.core.common.HealthSyncReport
import com.fernandocorreia.khepri.core.common.OnboardingGateway
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.health.permissions
import com.fernandocorreia.khepri.core.health.read.HealthRecords
import com.fernandocorreia.khepri.core.health.read.reading
import com.fernandocorreia.khepri.core.health.send.HealthUploader
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** iOS `HealthSync`: when Health Connect is read, how far back, and what the account has said about it. */
@Singleton
internal class HealthSync
@Inject
constructor(
    private val records: HealthRecords,
    private val transfer: HealthTransfer,
    private val uploader: HealthUploader,
    private val store: HealthSyncStore,
    private val signedIn: SignedInState,
    private val onboarding: OnboardingGateway,
    private val writes: AccountWrites,
    private val bus: DataChangeBus,
    @AccountScope private val scope: CoroutineScope,
) : HealthConnection {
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

    override val availability: HealthAvailability
        get() = records.availability

    @OptIn(ExperimentalCoroutinesApi::class)
    override val link: Flow<HealthLink> =
        signedIn.account.flatMapLatest { account ->
            if (account == null) flowOf(HealthLink()) else store.record(account).map { it.link() }
        }

    override suspend fun access(): Outcome<HealthAccess> = reading {
        val account = signedIn.account.value ?: return Outcome.Err(AppError.SignedOut)
        val asked = store.record(account).first().asked
        Outcome.Ok(HealthAccess(records.granted().isNotEmpty(), hasNewKinds = !asked.containsAll(wanted())))
    }

    override fun wanted(): Set<String> = records.supported().permissions()

    override suspend fun answered(switchOn: Boolean): Outcome<Boolean> = writes.run {
        reading {
            val account = signedIn.account.value ?: return@run Outcome.Err(AppError.SignedOut)
            val allowed = records.granted().isNotEmpty()
            val saved = store.update(account) { it.answered(wanted(), on = switchOn && allowed) }
            if (saved is Outcome.Err) saved else Outcome.Ok(allowed)
        }
    }

    override suspend fun answeredInOnboarding(userId: String): Outcome<Unit> = writes.run {
        reading {
            val allowed = records.granted().isNotEmpty()
            store.update(userId, { onboarding.onboardingProfile()?.userId == userId }) {
                it.answered(wanted(), on = allowed)
            }
        }
    }

    override suspend fun sync(): Outcome<HealthSyncEnd> {
        val work = start(announce = true) ?: return Outcome.Ok(HealthSyncEnd.Off)
        return try {
            work.await()
        } catch (expected: CancellationException) {
            currentCoroutineContext().ensureActive()
            // Signed out, or switched off meanwhile: nothing to say on either.
            Outcome.Err(AppError.SignedOut)
        }
    }

    override fun refresh() {
        start(announce = false)
    }

    override suspend fun stop(): Outcome<Unit> = writes.run {
        halted { account, under ->
            under?.cancel()
            // The last sync stays, so switching on again goes on from there.
            store.update(account) { it.copy(enabled = false) }
        }
    }

    override suspend fun stopAndDelete(): Outcome<Unit> = writes.run {
        halted { account, under ->
            // A request on its way ends first, or the server could store it after the delete.
            under?.join()
            val deleted = uploader.forget()
            // A failed delete leaves it on, for another try.
            if (deleted is Outcome.Err) deleted
            else {
                bus.changed(DataScope.Day)
                store.update(account) { SyncRecord(asked = it.asked) }
            }
        }
    }

    /** The sync for the account signed in: the one under way, or a new one. None signed out or while it is halted. */
    private fun start(announce: Boolean): Deferred<Outcome<HealthSyncEnd>>? {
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
                            finish(run, reading { transfer.run(account) { synchronized(lock) { halts > 0 } } })
                        }
                    running = run
                    // Started before the lock is let go: not yet active, it would not be found, nor could be stopped.
                    run.work.also { it.start() }
                }
            }
        }
    }

    /** After this a new caller begins a new sync, so nobody joins one that will not announce for them. */
    private fun finish(run: Run, end: Outcome<HealthSyncEnd>): Outcome<HealthSyncEnd> {
        val announce =
            synchronized(lock) {
                if (running === run) running = null
                run.announce
            }
        if (announce && end == Outcome.Ok(HealthSyncEnd.Done)) {
            bus.changed(DataScope.Day)
            bus.changed(DataScope.Training)
        }
        return end
    }

    /** Runs [change] while no sync begins, and one under way sends no further batch. */
    private suspend fun halted(change: suspend (account: String, under: Job?) -> Outcome<Unit>): Outcome<Unit> {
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

private fun SyncRecord.answered(wanted: Set<String>, on: Boolean) =
    copy(enabled = enabled || on, asked = asked + wanted)

private fun SyncRecord.link() =
    HealthLink(enabled, last?.let { HealthSyncReport(it, readings = readings, workouts = workouts) })
