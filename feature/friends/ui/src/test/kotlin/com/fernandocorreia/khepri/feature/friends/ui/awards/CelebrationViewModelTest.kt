package com.fernandocorreia.khepri.feature.friends.ui.awards

import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.feature.friends.domain.AwardsCenter
import com.fernandocorreia.khepri.feature.friends.domain.model.Award
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadOwnAwards
import com.fernandocorreia.khepri.feature.friends.ui.FakeAwards
import com.fernandocorreia.khepri.feature.friends.ui.FriendsModelTest
import com.fernandocorreia.khepri.feature.friends.ui.navigation.FakeSession
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CelebrationViewModelTest : FriendsModelTest() {
    private val server = FakeAwards().apply { fresh = listOf(previewStreak, previewFirstWorkout) }
    private val session = FakeSession("u1")
    private val center by lazy { AwardsCenter(server, bus, { session }, accountScope()) }
    private val model by lazy {
        CelebrationViewModel(center, LoadOwnAwards(server), navigator, session, clock).also { watch(it.state) }
    }

    private val shown: List<String>
        get() = model.state.value.awards.map { it.id }

    private val told: List<String>
        get() = server.asked.filter { it.startsWith("seen") }

    private fun send(vararg events: CelebrationEvent) {
        events.forEach(model::onEvent)
        settle()
    }

    private fun earn(vararg awards: Award) {
        server.fresh = awards.toList()
        center.refresh()
        settle()
    }

    private fun up() {
        model
        earn(previewStreak, previewFirstWorkout)
        send(CelebrationEvent.Free(true))
    }

    @Test
    fun `it waits until nothing else holds the person, then shows all that wait`() {
        model
        earn(previewStreak, previewFirstWorkout)
        assertEquals(emptyList<String>(), shown)
        send(CelebrationEvent.Free(true))
        assertEquals(listOf("streak_30", "workouts_1"), shown)
    }

    @Test
    fun `one earned while nothing holds the person shows at once`() {
        send(CelebrationEvent.Free(true))
        assertEquals(emptyList<String>(), shown)
        earn(previewStreak)
        assertEquals(listOf("streak_30"), shown)
    }

    @Test
    fun `once up it stays up, and one that arrives joins at the end`() {
        up()
        send(CelebrationEvent.Free(false))
        earn(previewMedal, previewStreak)
        assertEquals(listOf("streak_30", "workouts_1", "monthly-2026-09"), shown)
    }

    @Test
    fun `done tells the server of what was in front, and the rest waits for the next time`() {
        up()
        send(CelebrationEvent.InFront("streak_30"), CelebrationEvent.Done)
        assertEquals(emptyList<String>(), shown)
        assertEquals(listOf("seen streak_30"), told)
        send(CelebrationEvent.Free(false), CelebrationEvent.Free(true))
        assertEquals(listOf("workouts_1"), shown)
    }

    @Test
    fun `one that was passed over comes back with the next one earned`() {
        up()
        send(CelebrationEvent.InFront("streak_30"), CelebrationEvent.Done)
        earn(previewFirstWorkout, previewMedal)
        assertEquals(listOf("workouts_1", "monthly-2026-09"), shown)
    }

    @Test
    fun `view on profile opens your own over Progress`() {
        up()
        send(CelebrationEvent.InFront("streak_30"), CelebrationEvent.ViewProfile)
        assertEquals(listOf<AppDestination>(AppDestination.Tab(AppTab.Progress)), navigator.opened)
        assertEquals(listOf<Route>(Route.Profile("sam_lifts")), navigator.pushed)
        assertEquals(emptyList<String>(), shown)
        assertEquals(listOf("seen streak_30"), told)
    }

    @Test
    fun `without a handle, or when it cannot be read, it opens your awards`() {
        server.mine = previewAwards.copy(handle = null)
        up()
        send(CelebrationEvent.InFront("streak_30"), CelebrationEvent.ViewProfile)
        earn(previewMedal)
        server.refusal = offline
        send(CelebrationEvent.ViewProfile)
        assertEquals(listOf<Route>(Route.Section("awards"), Route.Section("awards")), navigator.pushed)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `a handle slow to arrive holds the way for a moment only, and is asked for once`() {
        server.gate = CompletableDeferred()
        up()
        send(CelebrationEvent.ViewProfile, CelebrationEvent.ViewProfile)
        assertEquals(emptyList<Route>(), navigator.pushed)
        assertEquals(2, shown.size)
        main.dispatcher.scheduler.advanceTimeBy(3_000)
        settle()
        assertEquals(listOf<Route>(Route.Section("awards")), navigator.pushed)
        assertEquals(emptyList<String>(), shown)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `done while the way is held stays where you are`() {
        server.gate = CompletableDeferred()
        up()
        send(CelebrationEvent.ViewProfile, CelebrationEvent.Done)
        main.dispatcher.scheduler.advanceTimeBy(3_000)
        settle()
        assertEquals(emptyList<Route>(), navigator.pushed)
        assertEquals(emptyList<AppDestination>(), navigator.opened)
    }

    @Test
    fun `it leaves with the account`() {
        up()
        session.account.value = null
        settle()
        assertEquals(emptyList<String>(), shown)
    }

    @Test
    fun `one still waiting as the account signs out never opens, there or for the next account`() {
        model
        send(CelebrationEvent.Free(false))
        earn(previewStreak)
        session.account.value = null
        settle()
        // The screens go before what is waiting is forgotten, so nothing holds the person any more.
        send(CelebrationEvent.Free(true))
        assertEquals(emptyList<String>(), shown)
        runBlocking { center.afterLogout(SignOutReason.Explicit) }
        session.account.value = "u2"
        settle()
        assertEquals(emptyList<String>(), shown)
    }

    @Test
    fun `another account starts with nothing up and nothing passed over`() {
        up()
        send(CelebrationEvent.InFront("streak_30"), CelebrationEvent.Done)
        earn(previewFirstWorkout, previewMedal)
        assertEquals(2, shown.size)
        send(CelebrationEvent.Done)
        runBlocking { center.afterLogout(SignOutReason.Explicit) }
        session.account.value = "u2"
        settle()
        earn(previewFirstWorkout)
        assertEquals(listOf("workouts_1"), shown)
        session.account.value = "u3"
        settle()
        assertEquals(emptyList<String>(), shown)
    }
}
