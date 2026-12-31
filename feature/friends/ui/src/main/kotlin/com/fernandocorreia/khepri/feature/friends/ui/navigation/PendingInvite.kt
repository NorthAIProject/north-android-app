package com.fernandocorreia.khepri.feature.friends.ui.navigation

import com.fernandocorreia.khepri.core.common.AccountScope
import com.fernandocorreia.khepri.core.common.ApplicationScope
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.isFinal
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.PendingLinks
import com.fernandocorreia.khepri.feature.friends.domain.usecase.RedeemInvite
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Redeems the invite a link left waiting (iOS `PendingInvite`): each time somebody is signed in, launch included, since
 * a link can be tapped before there is an account, when the app comes forward, and when Friends opens. The code stays
 * on disk until the server has answered, so a lost connection or a killed app leaves it for the next time. The server
 * takes a code twice.
 */
@Suppress("AccountStateNeedsCleaner") // Reset here, as the account changes.
@Singleton
class PendingInvite
@Inject
constructor(
    private val links: PendingLinks,
    private val redeemInvite: RedeemInvite,
    private val sending: InviteBeingSent,
    private val signedIn: SignedInState,
    @AccountScope private val account: CoroutineScope,
    @ApplicationScope scope: CoroutineScope,
) {
    private val oneAtATime = Mutex()
    private val news = MutableStateFlow(false)

    /** An invite has connected two people and Friends has not said so yet. */
    val connected: StateFlow<Boolean> = news.asStateFlow()

    init {
        scope.launch {
            signedIn.account.collect { id ->
                news.value = false
                if (id != null) redeem()
            }
        }
    }

    /** Friends has said so. */
    fun told() {
        news.value = false
    }

    /** Does nothing while nobody is signed in: signing in calls it. */
    fun redeem() {
        if (signedIn.account.value == null) return
        account.launch {
            oneAtATime.withLock {
                val invite = links.waiting().filterIsInstance<AppDestination.Invite>().firstOrNull() ?: return@withLock
                sending.invite = invite
                val answer = redeemInvite(invite.code)
                sending.invite = null
                if ((answer as? Outcome.Err)?.error?.isFinal != false) links.remove(invite)
                if (answer == Outcome.Ok(true)) news.value = true
            }
        }
    }
}
