package com.fernandocorreia.khepri.feature.workout.domain

import com.fernandocorreia.khepri.core.common.AccountScope
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.common.WorkoutDays
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.WorkoutDay
import com.fernandocorreia.khepri.feature.workout.domain.session.WorkoutPorts
import com.fernandocorreia.khepri.feature.workout.domain.session.WorkoutSession
import java.time.Clock
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The one workout of the signed-in account, kept while its screen comes and goes. */
@Singleton
class WorkoutHolder
@Inject
constructor(
    // Providers: the session runs this cleaner and the ports reach the session, so injecting them would be a cycle.
    private val days: Provider<WorkoutDays>,
    private val ports: Provider<WorkoutPorts>,
    private val signedInState: Provider<SignedInState>,
    private val clock: Clock,
    private val dispatchers: DispatcherProvider,
    @AccountScope accountScope: CoroutineScope,
) : SignOutCleaner {
    /** A workout runs on one thread, and ends with the account's session. */
    private val scope = CoroutineScope(accountScope.coroutineContext + dispatchers.main)
    private val order = Mutex()
    private val state = MutableStateFlow<WorkoutSession?>(null)

    /** The workout under way, or the one just over until it is [close]d. */
    val session: StateFlow<WorkoutSession?> = state.asStateFlow()

    /** Whose stored workout was looked for already. */
    private var restoredFor: String? = null

    /** The last one let go of. It may still be telling the server that it is over. */
    private var closed: WorkoutSession? = null

    /** Picks up what a killed app left under way. Does nothing after the first time for an account. */
    suspend fun restore() {
        withContext(dispatchers.main) { order.withLock { account()?.let { pickUp(it) } } }
    }

    /** Starts a plan's day. A workout already under way stays, and is the answer. */
    suspend fun start(planId: String, dayIndex: Int, weekday: String): Outcome<Unit> =
        withContext(dispatchers.main) {
            order.withLock {
                val account = account()
                if (account != null) pickUp(account)
                when {
                    account == null -> SIGNED_OUT
                    state.value?.workout?.value?.isOver == false -> Outcome.Ok(Unit)
                    else ->
                        when (val day = days.get().day(planId, dayIndex, weekday)) {
                            is Outcome.Ok -> begin(account, day.value)
                            is Outcome.Err -> day
                        }
                }
            }
        }

    /** Lets go of a workout that is over. */
    fun close() {
        if (state.value?.workout?.value?.isOver != true) return
        closed = state.value
        state.value = null
    }

    /**
     * The app is in front: an end the server never took is tried again. A finished workout on screen sees to its own.
     */
    fun onForeground() {
        val isShownFinished = state.value?.workout?.value?.isOver == true
        if (account() != null && !isShownFinished) settleEnds()
    }

    /** A workout under way goes with the sign-out, so the server's timer must not run on without it. */
    override suspend fun beforeLogout() {
        withContext(dispatchers.main) {
            val running = state.value?.workout?.value?.takeUnless { it.isOver }?.recorded
            running?.let { ports.get().timer.cancel(it.id) }
            ports.get().ends.settleAll()
        }
    }

    override suspend fun afterLogout(reason: SignOutReason) {
        withContext(dispatchers.main) {
            restoredFor = null
            closed = null
            state.value?.let {
                it.record.close()
                state.value = null
                ports.get().alerts.cancel()
                ports.get().presence.end()
            }
        }
    }

    private suspend fun begin(account: String, day: WorkoutDay): Outcome<Unit> {
        val previous = state.value ?: closed
        // Its place in the store is the next one's from here on.
        previous?.record?.write()
        if (account() != account) return SIGNED_OUT
        val session = WorkoutSession.begin(day, ports.get(), clock, scope, previous)
        state.value = session
        return if (session == null) Outcome.Err(AppError.NotFound(null)) else Outcome.Ok(Unit)
    }

    private suspend fun pickUp(account: String) {
        if (restoredFor == account) return
        val left = ports.get().store.load()
        if (account() != account) return
        restoredFor = account
        if (left != null && state.value == null) {
            state.value = WorkoutSession.resume(left, ports.get(), clock, scope)
        }
        settleEnds()
    }

    private fun settleEnds() {
        scope.launch {
            closed?.ending?.join()
            ports.get().ends.settleAll()
        }
    }

    private fun account() = signedInState.get().account.value

    private companion object {
        val SIGNED_OUT = Outcome.Err(AppError.SignedOut)
    }
}
