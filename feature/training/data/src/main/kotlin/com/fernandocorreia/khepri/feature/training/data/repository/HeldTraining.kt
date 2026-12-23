package com.fernandocorreia.khepri.feature.training.data.repository

import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.training.data.local.StoredTraining
import com.fernandocorreia.khepri.feature.training.domain.model.Plan
import com.fernandocorreia.khepri.feature.training.domain.model.TrainingNotice
import java.time.Instant
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What this process has read and changed. Everything the screens need changes in one step, never half at a time. */
internal data class Held(
    /** Null until the server answered in this process; what is on disk is shown until then. */
    val stored: StoredTraining? = null,
    val at: Instant = Instant.EPOCH,
    /** Goes up with every change the person makes, so a load that began before one does not undo it. */
    val changes: Int = 0,
    val otherDetails: Map<String, Plan> = emptyMap(),
    val replacedBy: Map<String, String> = emptyMap(),
    val notice: TrainingNotice? = null,
    val isEditing: Boolean = false,
)

/** [Held] for the signed-in account: an answer that comes after a sign-out or for another account changes nothing. */
@Singleton
internal class HeldTraining
@Inject
constructor(
    // A Provider: the session runs this cleaner, so injecting it directly would be a cycle.
    signedInState: Provider<SignedInState>
) : SignOutCleaner {
    private val signedIn by lazy { signedInState.get() }

    /** Never held across a call. */
    private val lock = Any()
    private val state = MutableStateFlow(Held())
    val held: StateFlow<Held> = state.asStateFlow()

    /** Runs [block] for the account signed in now, whose id it takes to [change]. */
    suspend fun <T> signedIn(block: suspend (String) -> Outcome<T>): Outcome<T> =
        signedIn.account.value?.let { block(it) } ?: Outcome.Err(AppError.SignedOut)

    /** Applies [change] while [account] is still signed in. Returns whether it changed anything. */
    fun change(account: String, change: (Held) -> Held): Boolean =
        synchronized(lock) {
            val before = state.value
            if (signedIn.account.value == account) state.value = change(before)
            state.value != before
        }

    override suspend fun afterLogout(reason: SignOutReason) {
        synchronized(lock) { state.value = Held() }
    }
}
