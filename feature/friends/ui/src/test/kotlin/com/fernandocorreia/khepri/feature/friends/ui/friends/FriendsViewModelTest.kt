package com.fernandocorreia.khepri.feature.friends.ui.friends

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.friends.domain.model.ConnectionChange
import com.fernandocorreia.khepri.feature.friends.domain.model.SharedThing
import com.fernandocorreia.khepri.feature.friends.domain.usecase.ChangeConnection
import com.fernandocorreia.khepri.feature.friends.domain.usecase.Follow
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadFeed
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadOverview
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadSharing
import com.fernandocorreia.khepri.feature.friends.domain.usecase.RedeemInvite
import com.fernandocorreia.khepri.feature.friends.domain.usecase.SetFeedKudos
import com.fernandocorreia.khepri.feature.friends.domain.usecase.SetHandle
import com.fernandocorreia.khepri.feature.friends.domain.usecase.SetSharing
import com.fernandocorreia.khepri.feature.friends.ui.FakeSocial
import com.fernandocorreia.khepri.feature.friends.ui.FriendsModelTest
import com.fernandocorreia.khepri.feature.friends.ui.awards.previewStreak
import com.fernandocorreia.khepri.feature.friends.ui.components.previewAna
import com.fernandocorreia.khepri.feature.friends.ui.components.previewPushDay
import com.fernandocorreia.khepri.feature.friends.ui.navigation.FakeLinks
import com.fernandocorreia.khepri.feature.friends.ui.navigation.FakeSession
import com.fernandocorreia.khepri.feature.friends.ui.navigation.InviteBeingSent
import com.fernandocorreia.khepri.feature.friends.ui.navigation.PendingInvite
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FriendsViewModelTest : FriendsModelTest() {
    private val server = FakeSocial()
    private val links = FakeLinks()
    private val saved = SavedStateHandle()
    private val refused = AppError.NotFound("Nobody has that handle.")

    private fun open() =
        FriendsViewModel(
                FriendsReads(LoadOverview(server), LoadFeed(server), LoadSharing(server)),
                FriendsWrites(
                    SetHandle(server, social),
                    Follow(server, social),
                    ChangeConnection(server, social),
                    SetSharing(server, writes, bus),
                    SetFeedKudos(server, writes),
                ),
                PendingInvite(
                    links,
                    RedeemInvite(server, social),
                    InviteBeingSent(links),
                    FakeSession("u1"),
                    accountScope(),
                    accountScope(),
                ),
                navigator,
                clock,
                bus,
                saved,
            )
            .also { watch(it.state) }

    private val model by lazy(::open)
    private val state
        get() = model.state.value

    private val page
        get() = (state.page.content as Loadable.Content).value

    private fun send(event: FriendsEvent) {
        model.onEvent(event)
        settle()
    }

    /** The read under way gives its answer; the one that would put it right waits. */
    private fun landFirstRead() {
        val first = server.readGate
        server.readGate = CompletableDeferred()
        first?.complete(Unit)
        settle()
    }

    private fun share(thing: SharedThing, on: Boolean) = send(FriendsEvent.Share(thing, on))

    @Test
    fun `only the overview decides whether the page is there`() {
        server.moments = Outcome.Err(offline)
        server.shared = Outcome.Err(offline)
        model
        assertEquals(previewOverview, page.overview)
        assertNull(page.feed)
        assertEquals(offline, page.feedError)
        assertNull(page.sharing)
        server.moments = Outcome.Ok(previewFeed)
        send(FriendsEvent.Refresh)
        assertEquals(previewFeed, page.feed)
    }

    @Test
    fun `without the overview it did not load, and later failures keep what is there`() {
        server.people = Outcome.Err(offline)
        model
        assertEquals(Loadable.Failed(offline), state.page.content)
        server.people = Outcome.Ok(previewOverview)
        send(FriendsEvent.Refresh)
        server.moments = Outcome.Err(offline)
        server.shared = Outcome.Err(offline)
        send(FriendsEvent.Refresh)
        assertEquals(previewFeed to previewSharing, page.feed to page.sharing)
        server.people = Outcome.Err(offline)
        send(FriendsEvent.Refresh)
        assertEquals(previewOverview, page.overview)
    }

    @Test
    fun `a waiting invite is redeemed as Friends opens, and it says so`() {
        links.kept += AppDestination.Invite("k7m2p9qx4r")
        model
        assertTrue(state.connected)
        assertEquals(1, server.asked.count { it.startsWith("redeem") })
        assertEquals(listOf(DataScope.Social), bus.emitted)
    }

    @Test
    fun `a link tapped with Friends open is redeemed on the ask`() {
        model
        assertFalse(state.connected)
        links.kept += AppDestination.Invite("k7m2p9qx4r")
        send(FriendsEvent.RedeemInvite)
        assertTrue(state.connected)
        assertEquals(FriendsEffect.Connected, runBlocking { model.effects.first() })
    }

    @Test
    fun `a handle is saved as the server keeps it, and the field shows that`() {
        model
        send(FriendsEvent.TypeHandle("@Sam_New"))
        send(FriendsEvent.SaveHandle)
        assertEquals("sam_new", page.overview.handle)
        assertEquals(LineForm(), state.handle)
    }

    @Test
    fun `a refused handle stays typed with the reason, through a reload and process death`() {
        model
        server.refusal = refused
        send(FriendsEvent.TypeHandle("taken"))
        send(FriendsEvent.SaveHandle)
        assertEquals(LineForm("taken", error = refused), state.handle)
        send(FriendsEvent.Refresh)
        assertEquals("taken", state.handle.typed)
        assertEquals("taken", open().state.value.handle.typed)
        send(FriendsEvent.TypeHandle("taken2"))
        assertNull(state.handle.error)
    }

    @Test
    fun `the reason a handle was refused is the field's own`() {
        model
        server.refusal = AppError.FieldValidation("That handle could not be saved.", mapOf("handle" to "It is taken."))
        send(FriendsEvent.TypeHandle("taken"))
        send(FriendsEvent.SaveHandle)
        assertEquals("It is taken.", (state.handle.error as AppError.FieldValidation).message)
    }

    @Test
    fun `clearing the handle is sent too`() {
        model
        send(FriendsEvent.TypeHandle(""))
        send(FriendsEvent.SaveHandle)
        assertTrue("handle " in server.asked)
        assertEquals("", page.overview.handle)
    }

    @Test
    fun `following somebody empties the field and reads the page again`() {
        model
        val before = server.reads
        send(FriendsEvent.TypeFollow("  "))
        send(FriendsEvent.Follow)
        assertFalse(server.asked.any { it.startsWith("follow") })
        send(FriendsEvent.TypeFollow(" ana_runs"))
        send(FriendsEvent.Follow)
        assertTrue("follow ana_runs" in server.asked)
        assertNull(state.follow.typed)
        assertEquals(before + 1, server.reads)
    }

    @Test
    fun `one follow goes out at a time, and what is typed meanwhile stays`() {
        model
        server.gate = CompletableDeferred()
        send(FriendsEvent.TypeFollow("ana"))
        send(FriendsEvent.Follow)
        send(FriendsEvent.TypeFollow("bo"))
        assertTrue(state.follow.sending)
        send(FriendsEvent.Follow)
        server.gate?.complete(Unit)
        settle()
        assertEquals(listOf("follow ana"), server.asked.filter { it.startsWith("follow") })
        assertEquals(LineForm("bo"), state.follow)
    }

    @Test
    fun `a switch shows as it flips, and a refusal puts it back`() {
        model
        server.gate = CompletableDeferred()
        server.refusal = offline
        share(SharedThing.Training, on = false)
        assertEquals(previewSharing.copy(training = false), page.sharing)
        server.gate?.complete(Unit)
        settle()
        assertEquals(previewSharing, page.sharing)
        assertEquals(offline, state.sharingError)
        server.refusal = null
        share(SharedThing.Training, on = false)
        assertNull(state.sharingError)
        assertEquals(Outcome.Ok(previewSharing.copy(training = false)), server.shared)
    }

    @Test
    fun `switches flipped one after another all count`() {
        model
        server.gate = CompletableDeferred()
        share(SharedThing.Training, on = false)
        share(SharedThing.Streaks, on = true)
        share(SharedThing.Training, on = true)
        server.gate?.complete(Unit)
        settle()
        assertEquals(previewSharing.copy(streaks = true), page.sharing)
        assertEquals(Outcome.Ok(previewSharing.copy(streaks = true)), server.shared)
        assertEquals(2, server.asked.count { it == "share" })
    }

    @Test
    fun `a read that began before a switch flipped does not flip it back`() {
        model
        server.readGate = CompletableDeferred()
        send(FriendsEvent.Refresh)
        share(SharedThing.Goals, on = false)
        landFirstRead()
        assertEquals(false, page.sharing?.goals)
    }

    @Test
    fun `kudos show at once, and a read that began before does not take them back`() {
        model
        server.readGate = CompletableDeferred()
        send(FriendsEvent.Refresh)
        send(FriendsEvent.Kudos(previewFeed[2]))
        assertEquals(1, page.feed?.get(2)?.kudos)
        landFirstRead()
        assertEquals(true, page.feed?.get(2)?.kudoed)
        assertEquals(emptyList<DataScope>(), bus.emitted)
    }

    @Test
    fun `refused kudos go back, with the reason under that moment`() {
        model
        server.refusal = offline
        send(FriendsEvent.Kudos(previewFeed[0]))
        assertEquals(previewFeed, page.feed)
        assertEquals(mapOf("f1" to offline), state.refused)
    }

    @Test
    fun `a change of a person is sent once, and a refusal shows under them`() {
        model
        val block = FriendsEvent.Change(previewAna, ConnectionChange.Block)
        server.gate = CompletableDeferred()
        server.refusal = offline
        send(block)
        send(block)
        assertEquals(setOf("a"), state.changing)
        server.gate?.complete(Unit)
        settle()
        assertEquals(1, server.asked.count { it == "Block a" })
        assertEquals(mapOf("a" to offline), state.refused)
        server.refusal = null
        send(block)
        assertEquals(emptyMap<String, AppError>(), state.refused)
        assertEquals(listOf(DataScope.Social), bus.emitted)
    }

    @Test
    fun `somebody blocked moves at once, before the page is read again`() {
        model
        server.readGate = CompletableDeferred()
        send(FriendsEvent.Change(previewAna, ConnectionChange.Block))
        val overview = page.overview
        assertFalse(previewAna in overview.following + overview.followers)
        assertTrue(previewAna in overview.blocked)
    }

    @Test
    fun `rows lead to the person, their workout and the leaderboard`() {
        model
        send(FriendsEvent.Profile("ana_runs"))
        send(FriendsEvent.Workout(previewAna, previewPushDay))
        send(FriendsEvent.Leaderboard)
        assertEquals(
            listOf(
                Route.Profile("ana_runs"),
                Route.ProfileWorkout("ana_runs", "s1", "Push day", "Ana Maria Reis"),
                Route.Leaderboard,
            ),
            navigator.pushed,
        )
    }

    @Test
    fun `a coin opens its award over the feed and closes`() {
        model
        send(FriendsEvent.OpenAward(previewStreak))
        assertEquals(previewStreak, state.opened)
        assertEquals(clock.zone, state.zone)
        send(FriendsEvent.CloseAward)
        assertNull(state.opened)
        assertTrue(navigator.pushed.isEmpty())
    }
}
