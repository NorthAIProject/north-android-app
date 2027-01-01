package com.fernandocorreia.khepri.feature.crews.ui.chat

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.feature.crews.domain.CrewOutbox
import com.fernandocorreia.khepri.feature.crews.domain.model.ChannelPlace
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewLiveEvent
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewMessage
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageAction
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageKind
import com.fernandocorreia.khepri.feature.crews.domain.model.Reaction
import com.fernandocorreia.khepri.feature.crews.domain.model.ReportReason
import com.fernandocorreia.khepri.feature.crews.domain.model.SendProgress
import com.fernandocorreia.khepri.feature.crews.domain.usecase.BlockMember
import com.fernandocorreia.khepri.feature.crews.ui.CrewsModelTest
import com.fernandocorreia.khepri.feature.crews.ui.FakeChat
import com.fernandocorreia.khepri.feature.crews.ui.FakeChat.Companion.GENERAL
import com.fernandocorreia.khepri.feature.crews.ui.FakeChat.Companion.ME
import com.fernandocorreia.khepri.feature.crews.ui.channelStores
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

/** iOS `CrewChatStoreTests`, and what Android adds to it. */
class ChannelStoreTest : CrewsModelTest() {
    private val chat = FakeChat()
    private val place = ChannelPlace("c1", GENERAL)
    private val page = CoroutineScope(SupervisorJob() + main.dispatcher)
    private val account = CoroutineScope(SupervisorJob() + main.dispatcher)
    private val outbox = CrewOutbox(chat, account)
    private val store by lazy { open() }
    private val state
        get() = store.state.value

    private val bodies
        get() = state.feed.messages.map { it.body }

    private fun open(scope: CoroutineScope = page) =
        channelStores(chat, BlockMember(server, writes), outbox).create(place, draft = "", scope).also { settle() }

    private fun send(vararg events: ChannelEvent) {
        events.forEach(store::onEvent)
        settle()
    }

    private fun live(vararg events: CrewLiveEvent) {
        events.forEach(store::onLive)
        settle()
    }

    private fun write(body: String) = send(ChannelEvent.Typed(body), ChannelEvent.Send)

    private fun posted(message: CrewMessage) = CrewLiveEvent.Posted(message.channelId.orEmpty(), message.seq)

    private fun hold() = CompletableDeferred<Unit>().also(chat.pageGates::addLast)

    @AfterEach
    fun close() {
        page.cancel()
        account.cancel()
    }

    @Test
    fun `messages are in order and none is there twice`() {
        chat.seed("one")
        chat.seed("two")
        assertEquals(listOf("one", "two"), store.state.value.feed.messages.map { it.body })
        val three = chat.seed("three")
        live(posted(three), posted(three))
        assertEquals(listOf("one", "two", "three"), bodies)
        assertTrue(state.feed.isLoaded)
    }

    @Test
    fun `signals that overlap ask once more, not once each`() {
        chat.seed("one")
        store
        val held = hold()
        live(posted(chat.seed("two")))
        live(posted(chat.seed("three")), posted(chat.seed("four")))
        chat.asked.clear()
        held.complete(Unit)
        settle()
        assertEquals(listOf("one", "two", "three", "four"), bodies)
        assertEquals(listOf("after 2"), chat.asked)
    }

    @Test
    fun `catching up goes on while pages come full`() {
        chat.seed("0")
        store
        repeat(120) { chat.seed("${it + 1}") }
        live(CrewLiveEvent.Posted(GENERAL, 121))
        assertEquals((0..120).map(Int::toString), bodies)
    }

    @Test
    fun `another channel's message, and one it has, are not read for`() {
        val one = chat.seed("one")
        store
        chat.asked.clear()
        live(posted(chat.seed("legs", channel = "legs")), posted(one))
        assertEquals(emptyList<String>(), chat.asked)
    }

    @Test
    fun `a change reads that message again, and one of another channel stays out`() {
        val one = chat.seed("one")
        val legs = chat.seed("legs", channel = "legs")
        store
        chat.change(one.id) { it.copy(body = "uno") }
        live(CrewLiveEvent.Changed(one.id), CrewLiveEvent.Changed(legs.id))
        assertEquals(listOf("uno"), bodies)
    }

    @Test
    fun `a message changed to hidden goes without an error`() {
        val one = chat.seed("one")
        chat.seed("two")
        store
        chat.hide(one.id)
        live(CrewLiveEvent.Changed(one.id))
        assertEquals(listOf("two"), bodies)
        assertNull(state.error)
    }

    @Test
    fun `every connection reads the channel again`() {
        val one = chat.seed("one")
        store
        chat.change(one.id) { it.copy(body = "uno") }
        chat.seed("two")
        live(CrewLiveEvent.Connected)
        assertEquals(listOf("uno", "two"), bodies)
        chat.seed("three")
        live(CrewLiveEvent.Resync)
        assertEquals(listOf("uno", "two", "three"), bodies)
    }

    @Test
    fun `the newest message, hidden while away, is gone after a reconnect`() {
        chat.seed("one")
        val two = chat.seed("two")
        store
        chat.hide(two.id)
        live(CrewLiveEvent.Connected)
        assertEquals(listOf("one"), bodies)
    }

    @Test
    fun `older messages come before, until there are none`() {
        repeat(5) { chat.seed("$it") }
        chat.pageSize = 2
        store
        assertEquals(listOf("3", "4"), bodies)
        send(ChannelEvent.LoadOlder)
        assertEquals(listOf("1", "2", "3", "4"), bodies)
        assertTrue(state.feed.hasOlder)
        send(ChannelEvent.LoadOlder)
        assertEquals(listOf("0", "1", "2", "3", "4"), bodies)
        assertFalse(state.feed.hasOlder)
    }

    @Test
    fun `reading history keeps its place over a reconnect`() {
        repeat(6) { chat.seed("$it") }
        chat.pageSize = 2
        store
        send(ChannelEvent.LoadOlder)
        chat.seed("6")
        live(CrewLiveEvent.Connected)
        assertEquals(listOf("1", "2", "3", "4", "5", "6"), bodies)
        assertTrue(state.feed.hasOlder)
    }

    @Test
    fun `a page asked for before a reload does not undo it`() {
        val one = chat.seed("one")
        store
        chat.seed("two")
        val held = hold()
        live(CrewLiveEvent.Posted(GENERAL, 2))
        chat.change("m2") { it.copy(body = "dos") }
        chat.hide(one.id)
        live(CrewLiveEvent.Connected)
        assertEquals(listOf("dos"), bodies)
        held.complete(Unit)
        settle()
        assertEquals(listOf("dos"), bodies)
    }

    @Test
    fun `a message sent while the channel loads survives the load`() {
        chat.seed("one")
        val held = hold()
        store
        write("mine")
        assertEquals(listOf("mine"), bodies)
        held.complete(Unit)
        settle()
        assertEquals(listOf("one", "mine"), bodies)
    }

    @Test
    fun `a change to a message from before what was read stays out`() {
        repeat(5) { chat.seed("$it") }
        chat.pageSize = 2
        store
        live(CrewLiveEvent.Changed("m1"))
        assertEquals(listOf("3", "4"), bodies)
        chat.asked.clear()
        live(CrewLiveEvent.Connected)
        assertEquals(listOf("newest"), chat.asked)
        send(ChannelEvent.LoadOlder)
        assertEquals(listOf("1", "2", "3", "4"), bodies)
    }

    @Test
    fun `a change to an old message is no trouble where everything read is gone`() {
        repeat(5) { chat.seed("$it") }
        chat.pageSize = 2
        store
        chat.hide("m4", "m5")
        live(CrewLiveEvent.Changed("m4"), CrewLiveEvent.Changed("m5"), CrewLiveEvent.Changed("m1"))
        assertEquals(emptyList<String>(), bodies)
        assertNull(state.error)
    }

    @Test
    fun `somebody else's message from just before yours is not lost, and not told as read before it shows`() {
        chat.seed("one")
        store
        val theirs = chat.seed("theirs")
        val held = hold()
        write("mine")
        send(ChannelEvent.SeenNewest)
        assertEquals(listOf("one", "mine"), bodies)
        assertEquals(listOf("read 1"), chat.asked.filter { it.startsWith("read") })
        held.complete(Unit)
        settle()
        live(posted(theirs))
        assertEquals(listOf("one", "theirs", "mine"), bodies)
        send(ChannelEvent.SeenNewest)
        assertEquals(listOf("read 1", "read 3"), chat.asked.filter { it.startsWith("read") })
    }

    @Test
    fun `a message that comes before the channel was ever read reads its newest page, not all of it`() {
        repeat(5) { chat.seed("$it") }
        chat.pageSize = 2
        chat.readError = offline
        store
        chat.readError = null
        live(posted(chat.seed("5")))
        assertEquals(listOf("4", "5"), bodies)
        assertTrue(state.feed.isLoaded)
        assertTrue(state.feed.hasOlder)
    }

    @Test
    fun `a page asked for before a report does not bring the message back`() {
        val one = chat.seed("one")
        chat.seed("two")
        store
        val held = hold()
        live(CrewLiveEvent.Connected)
        send(ChannelEvent.Act(MessageAction.Report, one), ChannelEvent.Report(ReportReason.Spam, ""))
        held.complete(Unit)
        settle()
        assertEquals(listOf("two"), bodies)
    }

    @Test
    fun `a failed read says why and keeps what is there`() {
        chat.seed("one")
        store
        chat.readError = offline
        live(CrewLiveEvent.Connected)
        assertEquals(listOf("one"), bodies)
        assertEquals(offline, state.error)
        chat.readError = null
        send(ChannelEvent.Reload)
        assertNull(state.error)
    }

    @Test
    fun `a sent message leaves the outbox for the channel at once`() {
        store
        val held = CompletableDeferred<Unit>().also { chat.gate = it }
        write("  hi  ")
        assertEquals(listOf("hi" to SendProgress.Sending), state.outgoing.map { it.body to it.progress })
        assertEquals("", state.composer.draft)
        held.complete(Unit)
        settle()
        assertEquals(listOf("hi"), bodies)
        assertEquals(emptyList<Any>(), state.outgoing)
    }

    @Test
    fun `nothing is sent for blanks`() {
        store
        chat.asked.clear()
        write("   ")
        assertEquals(emptyList<String>(), chat.asked)
    }

    @Test
    fun `sent again after a failure, it is one message`() {
        store
        chat.refusals += offline
        write("hi")
        val item = state.outgoing.single()
        assertEquals(SendProgress.Failed(offline), item.progress)
        send(ChannelEvent.Reload)
        assertEquals(item, state.outgoing.single())
        send(ChannelEvent.Retry(item.id))
        assertEquals(listOf("hi"), bodies)
        assertEquals(emptyList<Any>(), state.outgoing)
    }

    @Test
    fun `a failed one can be given up on, one on its way cannot`() {
        store
        chat.refusals += AppError.Refused("suspended", "You can't post right now.")
        write("hi")
        send(ChannelEvent.Discard(state.outgoing.single().id))
        assertEquals(emptyList<Any>(), state.outgoing)
        chat.gate = CompletableDeferred()
        write("ho")
        send(ChannelEvent.Discard(state.outgoing.single().id))
        assertEquals(1, state.outgoing.size)
    }

    @Test
    fun `a failed send is still there when the channel is opened again`() {
        store
        chat.refusals += offline
        write("hi")
        page.cancel()
        val again = open(account)
        assertEquals(listOf("hi"), again.state.value.outgoing.map { it.body })
    }

    @Test
    fun `a send goes on when the channel is left`() {
        store
        val held = CompletableDeferred<Unit>().also { chat.gate = it }
        write("hi")
        page.cancel()
        held.complete(Unit)
        settle()
        val again = open(account)
        assertEquals(listOf("hi"), again.state.value.feed.messages.map { it.body })
        assertEquals(emptyList<Any>(), again.state.value.outgoing)
    }

    @Test
    fun `the first post asks for the rules, and goes once they are accepted`() {
        chat.rulesAccepted = false
        store
        write("hi")
        assertNotNull(state.rules)
        assertEquals(SendProgress.NeedsRules, state.outgoing.single().progress)
        assertNull(state.error)
        send(ChannelEvent.CloseRules)
        write("ho")
        assertNotNull(state.rules)
        send(ChannelEvent.AcceptRules)
        assertNull(state.rules)
        assertEquals(listOf("hi", "ho"), bodies)
        assertEquals(emptyList<Any>(), state.outgoing)
    }

    @Test
    fun `rules that could not be accepted stay, with the reason`() {
        chat.rulesAccepted = false
        store
        write("hi")
        chat.refusals += offline
        send(ChannelEvent.AcceptRules)
        assertEquals(RulesState(error = offline), state.rules)
        assertEquals(SendProgress.NeedsRules, state.outgoing.single().progress)
    }

    @Test
    fun `a message waiting for the rules does not open them by itself later`() {
        chat.rulesAccepted = false
        store
        write("hi")
        assertNull(open(account).state.value.rules)
    }

    @Test
    fun `a reply names its message, once`() {
        val one = chat.seed("one")
        store
        send(ChannelEvent.Act(MessageAction.Reply, one))
        assertEquals(one, state.composer.replyTo)
        write("yes")
        write("and")
        assertEquals(listOf("send yes m1", "send and -"), chat.asked.filter { it.startsWith("send") })
        send(ChannelEvent.Typed("no"), ChannelEvent.Act(MessageAction.Reply, one), ChannelEvent.PlainMessage)
        assertEquals(ComposerState("no"), state.composer)
    }

    @Test
    fun `an edit starts from the words, and changes the message`() {
        val mine = chat.seed("5k at 7", ME)
        store
        send(ChannelEvent.Act(MessageAction.Edit, mine))
        assertEquals(ComposerState("5k at 7", editing = mine), state.composer)
        write("5k at 6")
        assertEquals(listOf("5k at 6"), bodies)
        assertEquals(ComposerState(), state.composer)
        send(ChannelEvent.Act(MessageAction.Edit, mine), ChannelEvent.PlainMessage)
        assertEquals(ComposerState(), state.composer)
    }

    @Test
    fun `a refused edit gives the words back`() {
        val mine = chat.seed("5k at 7", ME)
        store
        send(ChannelEvent.Act(MessageAction.Edit, mine))
        chat.refusals += offline
        write("5k at 6")
        assertEquals(ComposerState("5k at 6", editing = mine), state.composer)
        assertEquals(offline, state.error)
        send(ChannelEvent.ForgetError)
        assertNull(state.error)
    }

    @Test
    fun `a reaction is taken back by the next tap, and a double tap is one`() {
        val one = chat.seed("one")
        store
        val held = CompletableDeferred<Unit>().also { chat.gate = it }
        send(ChannelEvent.React(Reaction.Fire, one), ChannelEvent.React(Reaction.Fire, one))
        held.complete(Unit)
        settle()
        assertEquals(listOf("react m1 fire true"), chat.asked.filter { it.startsWith("react") })
        assertEquals(true, state.feed.messages.single().reactions.single().isMine)
        send(ChannelEvent.React(Reaction.Fire, state.feed.messages.single()))
        assertEquals(emptyList<Any>(), state.feed.messages.single().reactions)
    }

    @Test
    fun `pinning shows, and deleting asks first`() {
        val one = chat.seed("one", ME)
        store
        send(ChannelEvent.OpenMenu(one), ChannelEvent.Act(MessageAction.Pin, one))
        assertTrue(state.feed.messages.single().isPinned)
        assertNull(state.menu)
        send(ChannelEvent.Act(MessageAction.Unpin, one))
        assertFalse(state.feed.messages.single().isPinned)
        send(ChannelEvent.Act(MessageAction.Delete, one), ChannelEvent.No)
        assertFalse(state.feed.messages.single().isDeleted)
        send(ChannelEvent.Act(MessageAction.Delete, one), ChannelEvent.Yes)
        assertTrue(state.feed.messages.single().isDeleted)
        assertNull(state.question)
    }

    @Test
    fun `the menu of a message that went closes`() {
        val one = chat.seed("one")
        store
        send(ChannelEvent.OpenMenu(one))
        assertEquals(one, state.menu)
        chat.hide(one.id)
        live(CrewLiveEvent.Changed(one.id))
        assertNull(state.menu)
    }

    @Test
    fun `a reported message goes at once`() {
        val one = chat.seed("one")
        chat.seed("two")
        store
        chat.gate = CompletableDeferred()
        send(ChannelEvent.Act(MessageAction.Report, one), ChannelEvent.Report(ReportReason.Spam, "  "))
        assertEquals(listOf("two"), bodies)
        assertNull(state.reporting)
        assertTrue("report m1 spam null" in chat.asked)
    }

    @Test
    fun `a report that failed puts the message back in its place`() {
        val one = chat.seed("one")
        chat.seed("two")
        store
        chat.refusals += offline
        send(ChannelEvent.Act(MessageAction.Report, one), ChannelEvent.Report(ReportReason.Other, "Rude"))
        assertEquals(listOf("one", "two"), bodies)
        assertEquals(offline, state.error)
    }

    @Test
    fun `a failed report of a message that was not loaded adds none`() {
        val old = chat.seed("old")
        chat.seed("new")
        chat.pageSize = 1
        store
        chat.refusals += offline
        send(ChannelEvent.Act(MessageAction.Report, old), ChannelEvent.Report(ReportReason.Hate, ""))
        assertEquals(listOf("new"), bodies)
    }

    @Test
    fun `blocking takes all they wrote away, the newest too`() {
        chat.seed("mine", ME)
        chat.seed("one")
        val two = chat.seed("two")
        store
        send(ChannelEvent.Act(MessageAction.Block, two), ChannelEvent.No)
        assertEquals(emptyList<String>(), server.asked)
        chat.hideAuthor("leo")
        send(ChannelEvent.Act(MessageAction.Block, two), ChannelEvent.Yes)
        assertEquals(listOf("block leo"), server.asked)
        assertEquals(listOf("mine"), bodies)
    }

    @Test
    fun `a kind from a newer server keeps its place`() {
        chat.seed("poll", kind = MessageKind.Unknown)
        assertEquals(MessageKind.Unknown, store.state.value.feed.messages.single().kind)
    }

    @Test
    fun `what was seen is told once, and again if it was not heard`() {
        chat.seed("one")
        store
        fun told() = chat.asked.filter { it.startsWith("read") }
        chat.refusals += offline
        send(ChannelEvent.SeenNewest)
        assertNull(state.error)
        send(ChannelEvent.SeenNewest, ChannelEvent.SeenNewest)
        assertEquals(listOf("read 1", "read 1"), told())
        live(posted(chat.seed("two")))
        send(ChannelEvent.SeenNewest)
        assertEquals("read 2", told().last())
    }

    @Test
    fun `an empty channel has nothing to be read`() {
        store
        send(ChannelEvent.SeenNewest)
        assertEquals(listOf("newest"), chat.asked)
        assertTrue(state.isEmpty)
    }

    @Test
    fun `the pins are read while they are looked at, and what is reported or blocked leaves them too`() {
        chat.seed("mine", ME)
        val one = chat.seed("one")
        val two = chat.seed("two", "ana")
        chat.change(one.id) { it.copy(isPinned = true) }
        chat.change(two.id) { it.copy(isPinned = true) }
        store
        fun pins() = state.pins?.messages?.map { it.body }
        assertNull(state.pins)
        send(ChannelEvent.ShowPins)
        assertEquals(listOf("two", "one"), pins())
        send(ChannelEvent.Act(MessageAction.Report, two), ChannelEvent.Report(ReportReason.Spam, ""))
        assertEquals(listOf("one"), pins())
        chat.hideAuthor("leo")
        send(ChannelEvent.Act(MessageAction.Block, one), ChannelEvent.Yes)
        assertEquals(emptyList<String>(), pins())
        send(ChannelEvent.ClosePins)
        assertNull(state.pins)
    }

    @Test
    fun `a failed report puts the pin back too`() {
        val one = chat.seed("one")
        chat.change(one.id) { it.copy(isPinned = true) }
        store
        send(ChannelEvent.ShowPins)
        chat.refusals += offline
        send(ChannelEvent.Act(MessageAction.Report, one), ChannelEvent.Report(ReportReason.Spam, ""))
        assertEquals(listOf("one"), state.pins?.messages?.map { it.body })
        assertEquals(offline, state.error)
    }
}
