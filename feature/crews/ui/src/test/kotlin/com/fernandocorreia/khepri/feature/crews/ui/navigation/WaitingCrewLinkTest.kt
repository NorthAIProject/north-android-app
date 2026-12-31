package com.fernandocorreia.khepri.feature.crews.ui.navigation

import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.feature.crews.ui.CrewsModelTest
import com.fernandocorreia.khepri.feature.crews.ui.FakeLinks
import com.fernandocorreia.khepri.feature.crews.ui.FakeSession
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class WaitingCrewLinkTest : CrewsModelTest() {
    private val crew = AppDestination.CrewJoin("q8w3n5k2ht")
    private val invite = AppDestination.Invite("k7m2p9qx4r")
    private val session = FakeSession(null)
    private val links = FakeLinks(invite, crew)

    @Test
    fun `a crew's link nobody answered opens at sign-in, and the invite is Friends' own`() {
        watch { WaitingCrewLink(session, links, navigator).watch() }
        assertEquals(emptyList<AppDestination>(), navigator.opened)
        session.account.value = "u1"
        settle()
        assertEquals(listOf<AppDestination>(crew), navigator.opened)
    }

    @Test
    fun `an answered one does not`() {
        links.kept -= crew
        session.account.value = "u1"
        watch { WaitingCrewLink(session, links, navigator).watch() }
        assertEquals(emptyList<AppDestination>(), navigator.opened)
    }

    @Test
    fun `left unanswered, it asks the next account too`() {
        session.account.value = "u1"
        watch { WaitingCrewLink(session, links, navigator).watch() }
        session.account.value = null
        settle()
        session.account.value = "u2"
        settle()
        assertEquals(listOf<AppDestination>(crew, crew), navigator.opened)
    }
}
