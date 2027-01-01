package com.fernandocorreia.khepri.feature.crews.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.CrewsApi
import com.fernandocorreia.khepri.core.api.model.CrewUnreadListDto
import com.fernandocorreia.khepri.core.common.AccountScope
import com.fernandocorreia.khepri.core.common.CrewUnread
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.common.UnreadCounts
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** iOS `CrewUnread`. */
@Singleton
internal class CrewUnreadCounts
@Inject
constructor(
    private val crews: CrewsApi,
    // A Provider: the session runs this cleaner, so injecting it directly would be a cycle.
    private val signedIn: Provider<SignedInState>,
    @AccountScope private val scope: CoroutineScope,
) : CrewUnread, SignOutCleaner {
    private val mutable = MutableStateFlow(UnreadCounts())
    override val counts: StateFlow<UnreadCounts> = mutable.asStateFlow()

    /** Guards [generation] and the counts it speaks for. Never held across a call. */
    private val lock = Any()

    /** Moves on with each question and each thing forgotten, so a slow answer never brings back an older count. */
    private var generation = 0

    /** The newest question has no answer yet. */
    private var isAsking = false

    /** How many channels are being marked as read. */
    private val marking = MutableStateFlow(0)

    override fun refresh() {
        if (signedIn.get().account.value == null) return
        val asked =
            synchronized(lock) {
                isAsking = true
                ++generation
            }
        scope.launch {
            // The server would still count what it is being told was read.
            marking.first { it == 0 }
            val answer = apiCall(map = { it.toCounts() }) { crews.listCrewUnread() }
            synchronized(lock) {
                if (asked == generation) {
                    isAsking = false
                    if (answer is Outcome.Ok) mutable.value = answer.value
                }
            }
        }
    }

    /** Runs [mark], which tells the server that something was read. */
    suspend fun <T> marking(mark: suspend () -> T): T {
        marking.update { it + 1 }
        return try {
            mark()
        } finally {
            marking.update { it - 1 }
        }
    }

    /**
     * You are no longer in the crew. An answer on its way may still count it, so the other crews are asked for again.
     */
    fun forget(crewId: String) {
        val wasAsking =
            synchronized(lock) {
                generation++
                mutable.update { it.without(crewId) }
                isAsking
            }
        if (wasAsking) refresh()
    }

    override suspend fun afterLogout(reason: SignOutReason) =
        synchronized(lock) {
            generation++
            isAsking = false
            mutable.value = UnreadCounts()
        }
}

private fun CrewUnreadListDto.toCounts() =
    UnreadCounts(total, crews.associate { it.crewId.toString().lowercase() to (it.unread ?: 0) })
