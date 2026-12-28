package com.fernandocorreia.khepri.feature.friends.ui.awards

import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.friends.domain.model.AwardsPage
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadAwards
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadPersonAwards
import com.fernandocorreia.khepri.feature.friends.ui.FakeAwards
import com.fernandocorreia.khepri.feature.friends.ui.FriendsModelTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Your awards, then somebody's. */
class AwardsViewModelTest : FriendsModelTest() {
    private val awards = FakeAwards()
    private val model by lazy {
        AwardsViewModel(LoadAwards(awards), navigator, clock, bus).also { watch(it.state) }
    }

    private val shown: AwardsPage
        get() = (model.state.value.page.content as Loadable.Content).value

    private fun send(event: AwardsEvent) {
        model.onEvent(event)
        settle()
    }

    @Test
    fun `it marks what no device has celebrated`() {
        assertEquals(previewAwards, model.let { shown.awards })
        assertTrue(shown.isNew(previewFirstWorkout))
        assertFalse(shown.isNew(previewStreak))
    }

    @Test
    fun `an award opens over the list and closes`() {
        model
        send(AwardsEvent.Open(previewStreak))
        assertEquals(previewStreak, model.state.value.opened)
        send(AwardsEvent.CloseAward)
        assertNull(model.state.value.opened)
    }

    @Test
    fun `any write can earn a badge, so each reads the list again`() {
        model
        awards.mine = previewAwards.copy(earned = previewAwards.earned.take(1))
        bus.changed(DataScope.Training)
        settle()
        assertEquals(1, shown.awards.earned.size)
    }

    @Test
    fun `a reload that fails keeps the list and says it is old`() {
        model
        awards.refusal = offline
        send(AwardsEvent.Refresh)
        assertEquals(previewAwards, shown.awards)
        assertNotNull(model.state.value.page.stale)
    }

    @Test
    fun `awards that never loaded can be asked for again`() {
        awards.refusal = offline
        model
        assertEquals(Loadable.Failed(offline), model.state.value.page.content)
        awards.refusal = null
        send(AwardsEvent.Refresh)
        assertEquals(previewAwards, shown.awards)
    }

    @Test
    fun `back leaves the section`() {
        model
        send(AwardsEvent.Back)
        assertEquals(listOf<Route>(Route.Section("awards")), navigator.closed)
    }

    @Test
    fun `somebody's are read by handle, open one by one, and close to where they were`() {
        val route = Route.ProfileAwards("ana_runs", "Ana Maria Reis")
        val theirs = PersonAwardsViewModel(route, LoadPersonAwards(awards), navigator, clock).also { watch(it.state) }
        assertEquals(listOf("awards of ana_runs"), awards.asked)
        assertEquals("Ana Maria Reis", theirs.state.value.name)
        assertEquals(Loadable.Content(previewPersonAwards), theirs.state.value.page.content)
        theirs.onEvent(PersonAwardsEvent.Open(previewStreak))
        settle()
        assertEquals(previewStreak, theirs.state.value.opened)
        theirs.onEvent(PersonAwardsEvent.CloseAward)
        theirs.onEvent(PersonAwardsEvent.Back)
        settle()
        assertNull(theirs.state.value.opened)
        assertEquals(listOf<Route>(route), navigator.closed)
    }
}
