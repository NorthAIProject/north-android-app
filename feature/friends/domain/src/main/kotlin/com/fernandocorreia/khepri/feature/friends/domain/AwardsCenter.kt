package com.fernandocorreia.khepri.feature.friends.domain

import com.fernandocorreia.khepri.core.common.AccountScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.friends.domain.model.Award
import com.fernandocorreia.khepri.feature.friends.domain.repository.AwardsRepository
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Awards earned and not yet celebrated (iOS `AwardsCenter`), and the one place that says one was. The server is told
 * only once the person has seen it, so no other device repeats the moment, and what it was not told is told later.
 */
@Singleton
class AwardsCenter
@Inject
constructor(
    private val repository: AwardsRepository,
    private val bus: DataChangeBus,
    // A Provider: the session runs this cleaner, so injecting it directly would be a cycle.
    private val signedInState: Provider<SignedInState>,
    @AccountScope private val account: CoroutineScope,
) : SignOutCleaner {
    private val lock = Any()
    private val waiting = MutableStateFlow(emptyList<Award>())

    /** What the celebration shows, in the order it was earned. */
    val pending: StateFlow<List<Award>> = waiting.asStateFlow()

    /** Shown to the person, whether or not the server knows. */
    private val shown = mutableSetOf<String>()

    /** Never shrinks before sign-out, so an answer from before a [dismiss] cannot bring one back. */
    private val celebrated = mutableSetOf<String>()

    /** Celebrated, and not yet taken by the server. */
    private val owed = linkedSetOf<String>()

    /** Moves on at sign-out: work begun under an earlier one is dropped. */
    private var generation = 0

    private val reading = Mutex()
    private val telling = Mutex()

    /** The read that has not begun: whatever changes until then, it will see. */
    private var next: Job? = null

    /** Asks at sign-in and after any write, until cancelled. */
    suspend fun watch() {
        merge(signedInState.get().account.filterNotNull().map {}, bus.changes.map {}).collect { refresh() }
    }

    /** Asks what is unseen. While one read runs, more calls are followed by one more. A failed one changes nothing. */
    fun refresh() {
        if (signedInState.get().account.value == null) return
        synchronized(lock) {
                if (next?.isActive == true) return
                val started = generation
                account
                    .launch(start = CoroutineStart.LAZY) {
                        reading.withLock {
                            synchronized(lock) { next = null }
                            tellOwed(started)
                            (repository.unseen() as? Outcome.Ok)?.let { queue(it.value, started) }
                        }
                    }
                    .also { next = it }
            }
            .start()
    }

    /** The celebration has this one in front. */
    fun didShow(id: String) {
        synchronized(lock) { if (waiting.value.any { it.id == id }) shown += id }
    }

    /** The celebration closed: what it showed is seen, and what it did not get to waits for the next time. */
    fun dismiss() {
        val started =
            synchronized(lock) {
                val (seen, later) = waiting.value.partition { it.id in shown }
                waiting.value = later
                seen.forEach {
                    celebrated += it.id
                    owed += it.id
                }
                generation
            }
        account.launch { tellOwed(started) }
    }

    override suspend fun afterLogout(reason: SignOutReason) {
        synchronized(lock) {
            generation += 1
            waiting.value = emptyList()
            shown.clear()
            celebrated.clear()
            owed.clear()
            next = null
        }
    }

    private fun queue(unseen: List<Award>, started: Int) {
        synchronized(lock) {
            if (generation != started) return
            val known = celebrated + waiting.value.map { it.id }
            waiting.value += unseen.filter { it.id !in known }
        }
    }

    private suspend fun tellOwed(started: Int) {
        telling.withLock {
            val ids = synchronized(lock) { owed.toList() }
            for (id in ids) {
                if (synchronized(lock) { generation != started }) return
                if (repository.markSeen(id).isFinal()) {
                    synchronized(lock) { if (generation == started) owed -= id }
                }
            }
        }
    }
}

/** Taken, or not an award this account holds. */
private fun Outcome<Unit>.isFinal() = this is Outcome.Ok || (this as? Outcome.Err)?.error is AppError.NotFound
