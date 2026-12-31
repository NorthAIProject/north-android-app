package com.fernandocorreia.khepri.feature.crews.ui.navigation

import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.NavCommand
import com.fernandocorreia.khepri.core.navigation.QueuedNavigator
import com.fernandocorreia.khepri.feature.crews.ui.CrewsModelTest
import com.fernandocorreia.khepri.feature.crews.ui.FakeLinks
import com.fernandocorreia.khepri.feature.crews.ui.FakeSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class WaitingCrewLinkTest : CrewsModelTest() {
    private val crew = AppDestination.CrewJoin("q8w3n5k2ht")
    private val invite = AppDestination.Invite("k7m2p9qx4r")
    private val session = FakeSession(null)
    private val links = FakeLinks(invite, crew)
    private val queue = QueuedNavigator(links, CoroutineScope(Dispatchers.Unconfined))
    private val asked
        get() = queue.pending.value

    @Test
    fun `a crew's link nobody answered opens at sign-in, and the invite is Friends' own`() {
        watch { WaitingCrewLink(session, queue).watch() }
        assertEquals(emptyList<NavCommand>(), asked)
        session.account.value = "u1"
        settle()
        assertEquals(listOf<NavCommand>(NavCommand.AskAgain(crew)), asked)
    }

    @Test
    fun `an answered one does not`() {
        links.kept -= crew
        session.account.value = "u1"
        watch { WaitingCrewLink(session, queue).watch() }
        assertEquals(emptyList<NavCommand>(), asked)
    }

    @Test
    fun `left unanswered, it asks the next account too`() {
        session.account.value = "u1"
        watch { WaitingCrewLink(session, queue).watch() }
        session.account.value = null
        settle()
        session.account.value = "u2"
        settle()
        assertEquals(List(2) { NavCommand.AskAgain(crew) }, asked)
    }
}
