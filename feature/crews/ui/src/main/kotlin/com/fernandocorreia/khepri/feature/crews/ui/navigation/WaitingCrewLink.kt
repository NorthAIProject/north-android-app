package com.fernandocorreia.khepri.feature.crews.ui.navigation

import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.PendingLinks
import javax.inject.Inject
import kotlinx.coroutines.flow.filterNotNull

/**
 * Opens the question a crew's link left unanswered, each time somebody is signed in, launch included: the link was
 * tapped before there was an account, or the app was killed over it. Not each time the app comes forward, where it
 * would take the place of whatever sheet is being filled in.
 */
class WaitingCrewLink
@Inject
constructor(
    private val signedIn: SignedInState,
    private val links: PendingLinks,
    private val navigator: Navigator,
) {
    suspend fun watch() {
        signedIn.account.filterNotNull().collect {
            links.waiting().filterIsInstance<AppDestination.CrewJoin>().forEach(navigator::open)
        }
    }
}
