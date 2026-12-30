package com.fernandocorreia.khepri.core.health.sync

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
import com.fernandocorreia.khepri.core.health.HealthKind
import com.fernandocorreia.khepri.core.health.HealthUse
import com.fernandocorreia.khepri.core.health.background.HealthChanges
import com.fernandocorreia.khepri.core.health.background.HealthWork
import com.fernandocorreia.khepri.core.health.permissions
import com.fernandocorreia.khepri.core.health.read.HealthRecords
import com.fernandocorreia.khepri.core.health.read.answered
import com.fernandocorreia.khepri.core.health.read.reading
import com.fernandocorreia.khepri.core.health.send.HealthUploader
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** iOS `HealthSync`: what the account has said about Health Connect, and the syncs a person or the app asks for. */
@Singleton
internal class HealthSync
@Inject
constructor(
    private val records: HealthRecords,
    private val changes: HealthChanges,
    private val runs: SyncRuns,
    private val uploader: HealthUploader,
    private val store: HealthSyncStore,
    private val signedIn: SignedInState,
    private val onboarding: OnboardingGateway,
    private val writes: AccountWrites,
    private val bus: DataChangeBus,
    private val work: HealthWork,
) : HealthConnection {
    /** What the phone allowed when the wizard asked; null when that is not known. */
    @Suppress("AccountStateNeedsCleaner") // The phone's, not an account's, and taken again each time the wizard asks.
    @Volatile
    private var allowedBefore: Set<HealthKind>? = null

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
        Outcome.Ok(
            HealthAccess(
                anythingAllowed = records.allowed().isNotEmpty(),
                hasNewKinds = !asked.containsAll(wanted()),
                inBackground = if (changes.canRead) answered(ANSWER_LIMIT) { changes.mayRead() } else null,
            )
        )
    }

    override fun wanted(): Set<String> = buildSet {
        addAll(records.supported().permissions())
        add(HealthUse.SaveWorkouts.permission)
        if (changes.canRead) add(HealthUse.ReadInBackground.permission)
    }

    override suspend fun answered(switchOn: Boolean): Outcome<Boolean> = writes.run {
        reading {
            val account = signedIn.account.value ?: return@run Outcome.Err(AppError.SignedOut)
            val allowed = records.allowed().isNotEmpty()
            val saved = store.update(account) { it.answered(wanted(), on = switchOn && allowed) }
            if (saved is Outcome.Err) saved else Outcome.Ok(allowed)
        }
    }

    override suspend fun askInOnboarding(): Set<String> {
        allowedBefore = (reading { Outcome.Ok(records.allowed()) } as? Outcome.Ok)?.value
        return wanted()
    }

    override suspend fun answeredInOnboarding(userId: String): Outcome<Unit> = writes.run {
        reading {
            val before = allowedBefore
            val isNew = before != null && (records.allowed() - before).isNotEmpty()
            val saved =
                store.update(userId, { onboarding.onboardingProfile()?.userId == userId }) {
                    it.answered(wanted(), on = isNew)
                }
            // Sent back to the wizard while signed in: its end changes no account, so nothing else would begin a sync.
            if (saved is Outcome.Ok && signedIn.account.value == userId) refresh()
            saved
        }
    }

    override suspend fun sync(): Outcome<HealthSyncEnd> = runs.sync(announce = true)

    override fun refresh() {
        runs.start()
    }

    override suspend fun stop(): Outcome<Unit> = writes.run {
        runs.halted { account, under ->
            under?.cancel()
            // The last sync stays, so switching on again goes on from there.
            store.update(account) { it.copy(enabled = false) }.also { work.cancel() }
        }
    }

    override suspend fun stopAndDelete(): Outcome<Unit> = writes.run {
        runs.halted { account, under ->
            // A request on its way ends first, or the server could store it after the delete.
            under?.join()
            val deleted = uploader.forget()
            // A failed delete leaves it on, for another try.
            if (deleted is Outcome.Err) deleted
            else {
                bus.changed(DataScope.Day)
                store.update(account) { SyncRecord(asked = it.asked) }.also { work.cancel() }
            }
        }
    }
}

private val ANSWER_LIMIT = 10.seconds

/** No data is read for it, and a button waits for it: the limit is far shorter than a read's. */
private suspend fun HealthRecords.allowed(): Set<HealthKind> = answered(ANSWER_LIMIT) { granted() }

private fun SyncRecord.answered(wanted: Set<String>, on: Boolean) =
    copy(enabled = enabled || on, asked = asked + wanted)

private fun SyncRecord.link() =
    HealthLink(enabled, last?.let { HealthSyncReport(it, readings = readings, workouts = workouts) })
