package com.fernandocorreia.khepri.feature.crews.ui.space

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.crews.domain.CrewOutbox
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewChannel
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewLiveEvent
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageAction
import com.fernandocorreia.khepri.feature.crews.domain.model.MessagePage
import com.fernandocorreia.khepri.feature.crews.domain.model.NotifyLevel
import com.fernandocorreia.khepri.feature.crews.domain.usecase.BlockMember
import com.fernandocorreia.khepri.feature.crews.domain.usecase.FollowCrew
import com.fernandocorreia.khepri.feature.crews.domain.usecase.LoadCrewSpace
import com.fernandocorreia.khepri.feature.crews.domain.usecase.SetCrewNotify
import com.fernandocorreia.khepri.feature.crews.ui.CrewsModelTest
import com.fernandocorreia.khepri.feature.crews.ui.FakeChat
import com.fernandocorreia.khepri.feature.crews.ui.FakeChat.Companion.ME
import com.fernandocorreia.khepri.feature.crews.ui.FakeSession
import com.fernandocorreia.khepri.feature.crews.ui.FakeSpace
import com.fernandocorreia.khepri.feature.crews.ui.FakeUnread
import com.fernandocorreia.khepri.feature.crews.ui.channelStores
import com.fernandocorreia.khepri.feature.crews.ui.chat.ChannelEvent
import com.fernandocorreia.khepri.feature.crews.ui.components.previewSpace
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CrewSpaceViewModelTest : CrewsModelTest() {
    private val space = FakeSpace()
    private val chat = FakeChat()
    private val unread = FakeUnread()
    private val account = CoroutineScope(SupervisorJob() + main.dispatcher)
    private val outbox = CrewOutbox(chat, account)
    private val saved = SavedStateHandle()
    private val route = Route.CrewSpace("c1", null, "o1", "Runners")
    private val gone = Outcome.Err(AppError.NotFound(null))
    private val model by lazy { model() }
    private val state
        get() = model.state.value

    private val channels
        get() = state.space?.channels.orEmpty().associate { it.id to it.unread }

    private fun model(route: Route.CrewSpace = this.route, saved: SavedStateHandle = this.saved) =
        CrewSpaceViewModel(
                route,
                SpaceAccess(
                    LoadCrewSpace(space),
                    FollowCrew(space),
                    SetCrewNotify(space, immediateAccountWrites()),
                    FakeSession(ME),
                    unread,
                    bus,
                ),
                channelStores(chat, BlockMember(server, writes), outbox),
                navigator,
                clock,
                saved,
            )
            .also { watch(it.state) }

    private fun send(vararg events: CrewSpaceEvent) {
        events.forEach(model::onEvent)
        settle()
    }

    private fun channel(event: ChannelEvent) = send(CrewSpaceEvent.Channel(event))

    private fun say(vararg events: CrewLiveEvent) {
        events.forEach(space::say)
        settle()
    }

    @AfterEach fun close() = account.cancel()

    @Test
    fun `it opens on the chat of its first channel, under the name it was opened with`() {
        chat.seed("hello")
        val held = CompletableDeferred<Unit>().also(space.gates::addLast)
        assertEquals("Runners", state.title)
        assertNull(state.chat)
        held.complete(Unit)
        settle()
        assertEquals("Morning runners", state.title)
        assertEquals(CrewHalf.Chat, state.half)
        assertEquals("general", state.channel?.name)
        assertEquals(listOf("hello"), state.chat?.feed?.messages?.map { it.body })
        assertEquals(ME, state.reader.id)
    }

    @Test
    fun `a link opens its channel, however it spells it, and one that is gone opens the first`() {
        assertEquals("legs", model(route.copy(channelId = "LEGS")).state.value.channel?.id)
        assertEquals("general", model(route.copy(channelId = "arms"), SavedStateHandle()).state.value.channel?.id)
    }

    @Test
    fun `opening a channel reads it and takes its count away`() {
        chat.seed("squats", channel = "legs")
        assertEquals(mapOf("general" to 0, "legs" to 3), channels)
        assertTrue(state.hasUnreadElsewhere)
        send(CrewSpaceEvent.OpenChannel("legs"))
        assertEquals(listOf("squats"), state.chat?.feed?.messages?.map { it.body })
        assertEquals(mapOf("general" to 0, "legs" to 0), channels)
        assertFalse(state.hasUnreadElsewhere)
    }

    @Test
    fun `a message in another channel counts there, and one here is shown`() {
        send(CrewSpaceEvent.Started)
        say(CrewLiveEvent.Posted("legs", 9))
        assertEquals(mapOf("general" to 0, "legs" to 4), channels)
        say(CrewLiveEvent.Posted("general", chat.seed("hello").seq))
        assertEquals(listOf("hello"), state.chat?.feed?.messages?.map { it.body })
        assertEquals(0, channels["general"])
    }

    @Test
    fun `the crew is followed only while somebody looks, and every connection reads all of it again`() {
        model
        assertEquals(0, space.followers)
        send(CrewSpaceEvent.Started, CrewSpaceEvent.Started)
        assertEquals(1, space.followers)
        chat.seed("missed")
        space.asked.clear()
        say(CrewLiveEvent.Connected)
        assertEquals(listOf("space"), space.asked)
        assertEquals(listOf("missed"), state.chat?.feed?.messages?.map { it.body })
        send(CrewSpaceEvent.Stopped)
        assertEquals(0, space.followers)
        send(CrewSpaceEvent.Started)
        assertEquals(1, space.followers)
    }

    @Test
    fun `new channels are read, and the open one gives way when it is gone`() {
        send(CrewSpaceEvent.OpenChannel("legs"), CrewSpaceEvent.Started)
        val arms = CrewChannel("arms", "arms", unread = 1)
        space.answer = Outcome.Ok(previewSpace.copy(channels = previewSpace.channels + arms))
        say(CrewLiveEvent.Channels)
        assertEquals("legs", state.channel?.id)
        assertEquals(mapOf("general" to 0, "legs" to 0, "arms" to 1), channels)
        space.answer = Outcome.Ok(previewSpace.copy(channels = previewSpace.channels.take(1)))
        say(CrewLiveEvent.Channels)
        assertEquals("general", state.channel?.id)
    }

    @Test
    fun `you are told when you are taken out, and not when somebody else is`() {
        send(CrewSpaceEvent.Started)
        say(CrewLiveEvent.Removed("u2"))
        assertFalse(state.isGone)
        say(CrewLiveEvent.Removed(ME))
        assertTrue(state.isGone)
        assertEquals(0, space.followers)
        send(CrewSpaceEvent.Started)
        assertEquals(0, space.followers)
        send(CrewSpaceEvent.Back)
        assertEquals(listOf<Route>(route), navigator.closed)
    }

    @Test
    fun `a crew that closed says so however it is found out`() {
        send(CrewSpaceEvent.Started)
        say(CrewLiveEvent.Removed(null))
        assertTrue(state.isGone)
        space.answer = gone
        assertTrue(model(saved = SavedStateHandle()).state.value.isGone)
    }

    @Test
    fun `a channel that is not found makes the crew look again`() {
        model
        space.answer = Outcome.Ok(previewSpace.copy(channels = previewSpace.channels.drop(1)))
        chat.readError = AppError.NotFound(null)
        channel(ChannelEvent.Reload)
        assertEquals("legs", state.channel?.id)
    }

    @Test
    fun `somebody blocked anywhere else is gone from the chat too`() {
        chat.seed("hello")
        chat.seed("mine", ME)
        assertEquals(2, state.chat?.feed?.messages?.size)
        chat.hideAuthor("leo")
        bus.changed(DataScope.Social)
        settle()
        assertEquals(listOf("mine"), state.chat?.feed?.messages?.map { it.body })
    }

    @Test
    fun `the badges are asked for again once nobody looks`() {
        send(CrewSpaceEvent.Started)
        assertEquals(0, unread.asked)
        send(CrewSpaceEvent.Stopped)
        assertEquals(1, unread.asked)
    }

    @Test
    fun `what is on disk is there at once and stays without a network, to be read and not acted on`() {
        val hello = chat.seed("hello")
        space.kept = previewSpace
        chat.kept["general"] = MessagePage(listOf(hello), hasOlder = true)
        chat.readError = offline
        space.answer = Outcome.Err(offline)
        assertEquals("general", state.channel?.id)
        assertEquals(listOf(hello), state.chat?.feed?.messages)
        assertEquals(false, state.chat?.feed?.isLoaded)
        assertEquals(offline, state.chat?.feed?.error)
        chat.readError = null
        chat.hide(hello.id)
        channel(ChannelEvent.Reload)
        assertEquals(true, state.chat?.feed?.isLoaded)
        assertEquals(emptyList<Any>(), state.chat?.feed?.messages)
    }

    @Test
    fun `a channel asked for that the disk does not know is waited for, not swapped for the first`() {
        space.kept = previewSpace.copy(channels = previewSpace.channels.take(1))
        val held = CompletableDeferred<Unit>().also(space.gates::addLast)
        val opened = model(route.copy(channelId = "legs"))
        assertEquals("Morning runners", opened.state.value.title)
        assertNull(opened.state.value.channel)
        held.complete(Unit)
        settle()
        assertEquals("legs", opened.state.value.channel?.id)
    }

    @Test
    fun `it says why it did not load, and can be asked again`() {
        space.answer = Outcome.Err(offline)
        assertEquals(offline, state.error)
        assertNull(state.space)
        space.answer = Outcome.Ok(previewSpace)
        send(CrewSpaceEvent.Reload)
        assertNull(state.error)
        assertNotNull(state.chat)
    }

    @Test
    fun `a link for the crew already open goes to its chat and channel`() {
        send(CrewSpaceEvent.Show(CrewHalf.Challenge), CrewSpaceEvent.Reopened("LEGS"))
        assertEquals(CrewHalf.Chat, state.half)
        assertEquals("legs", state.channel?.id)
        send(CrewSpaceEvent.Reopened(null))
        assertEquals("legs", state.channel?.id)
    }

    @Test
    fun `a link for a channel this page has not heard of reads the crew first, whatever was on its way`() {
        model
        val held = CompletableDeferred<Unit>().also(space.gates::addLast)
        send(CrewSpaceEvent.Reload)
        space.answer = Outcome.Ok(previewSpace.copy(channels = previewSpace.channels + CrewChannel("arms", "arms")))
        send(CrewSpaceEvent.Reopened("arms"))
        assertEquals("general", state.channel?.id)
        held.complete(Unit)
        settle()
        assertEquals("arms", state.channel?.id)
    }

    @Test
    fun `what is being written is kept for its channel and over the end of the process, an edit is not`() {
        val mine = chat.seed("5k at 7", ME)
        model
        channel(ChannelEvent.Typed("see you"))
        send(CrewSpaceEvent.OpenChannel("legs"))
        assertEquals("", state.chat?.composer?.draft)
        channel(ChannelEvent.Typed("squats?"))
        val again = model(saved = SavedStateHandle(saved.keys().associateWith { saved.get<Any>(it) }))
        assertEquals("legs", again.state.value.channel?.id)
        assertEquals("squats?", again.state.value.chat?.composer?.draft)
        send(CrewSpaceEvent.OpenChannel("general"))
        assertEquals("see you", state.chat?.composer?.draft)
        channel(ChannelEvent.Act(MessageAction.Edit, mine))
        send(CrewSpaceEvent.OpenChannel("legs"), CrewSpaceEvent.OpenChannel("general"))
        assertEquals("see you", state.chat?.composer?.draft)
    }

    @Test
    fun `notifications are saved with the mute's end, and one that is on is kept`() {
        val until = Instant.parse("2026-10-21T08:00:00Z")
        space.answer = Outcome.Ok(previewSpace.copy(mutedUntil = until))
        model
        assertTrue(state.isQuiet)
        send(CrewSpaceEvent.ShowNotify, CrewSpaceEvent.EditNotify { it.copy(level = NotifyLevel.Mentions) })
        send(CrewSpaceEvent.SaveNotify)
        assertEquals("notify Mentions $until", space.asked.last())
        assertNull(state.notifying)
        assertEquals(NotifyLevel.Mentions, state.space?.notify)
        send(CrewSpaceEvent.ShowNotify, CrewSpaceEvent.EditNotify { it.copy(mute = Mute.Hour) })
        send(CrewSpaceEvent.SaveNotify)
        assertEquals(clock.instant() + Duration.ofHours(1), state.space?.mutedUntil)
        send(CrewSpaceEvent.ShowNotify, CrewSpaceEvent.EditNotify { it.copy(mute = Mute.Off) })
        send(CrewSpaceEvent.SaveNotify)
        assertFalse(state.isQuiet)
    }

    @Test
    fun `notifications that were not saved say so and stay`() {
        space.refusal = offline
        send(CrewSpaceEvent.ShowNotify, CrewSpaceEvent.EditNotify { it.copy(level = NotifyLevel.Nothing) })
        send(CrewSpaceEvent.SaveNotify)
        assertEquals(offline, state.notifying?.error)
        assertEquals(NotifyLevel.Nothing, state.notifying?.level)
        assertEquals(NotifyLevel.All, state.space?.notify)
        send(CrewSpaceEvent.CloseNotify)
        assertNull(state.notifying)
    }
}
