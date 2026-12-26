package com.fernandocorreia.khepri.feature.friends.data.repository

import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.feature.friends.domain.model.WorkoutCard
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton

/**
 * The workout cards the feed and the profiles have shown, so opening one starts from what the reader tapped (iOS hands
 * the card to the screen; a route holds only ids). In memory, the newest [KEPT], until sign-out.
 */
@Singleton
internal class SeenCards
@Inject
constructor(
    // A Provider: the session runs this cleaner, so injecting it directly would be a cycle.
    signedInState: Provider<SignedInState>
) : SignOutCleaner {
    private val signedIn by lazy { signedInState.get() }
    private val lock = Any()
    private val cards = LinkedHashMap<String, WorkoutCard>()

    fun account(): String? = signedIn.account.value

    /** Keeps [seen], read for [account], unless that account has left meanwhile. */
    fun keep(account: String?, seen: List<WorkoutCard>) {
        synchronized(lock) {
            if (account == null || signedIn.account.value != account) return
            seen.forEach {
                cards.remove(it.id)
                cards[it.id] = it
            }
            while (cards.size > KEPT) cards.remove(cards.keys.first())
        }
    }

    fun find(id: String): WorkoutCard? = synchronized(lock) { cards[id] }

    override suspend fun afterLogout(reason: SignOutReason) {
        synchronized(lock) { cards.clear() }
    }

    private companion object {
        const val KEPT = 200
    }
}
