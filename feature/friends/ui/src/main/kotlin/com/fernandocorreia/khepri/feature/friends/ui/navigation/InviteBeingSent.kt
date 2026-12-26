package com.fernandocorreia.khepri.feature.friends.ui.navigation

import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.PendingLinks
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The invite [PendingInvite] has asked the server about and has no answer for. Somebody who signs out then has used it:
 * it must not connect the next account. A session that ended by itself keeps it, since the server took nothing from it.
 */
@Singleton
class InviteBeingSent @Inject constructor(private val links: PendingLinks) : SignOutCleaner {
    @Volatile internal var invite: AppDestination.Invite? = null

    override suspend fun afterLogout(reason: SignOutReason) {
        val sent = invite
        invite = null
        if (sent != null && reason == SignOutReason.Explicit) links.remove(sent)
    }
}
