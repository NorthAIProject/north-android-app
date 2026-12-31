package com.fernandocorreia.khepri.feature.crews.ui.chat

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.crews.domain.CrewOutbox
import com.fernandocorreia.khepri.feature.crews.domain.model.ChannelPlace
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewLiveEvent
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewMessage
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageAction
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageBody
import com.fernandocorreia.khepri.feature.crews.domain.model.Outgoing
import com.fernandocorreia.khepri.feature.crews.domain.model.SendProgress
import com.fernandocorreia.khepri.feature.crews.domain.usecase.ReadChannel
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One open channel (iOS `CrewChatStore` and what `ChannelView` holds), for as long as its [scope] lives. */
class ChannelStore
@AssistedInject
constructor(
    @Assisted val place: ChannelPlace,
    @Assisted draft: String,
    @Assisted private val scope: CoroutineScope,
    read: ReadChannel,
    private val writes: ChannelWrites,
    private val outbox: CrewOutbox,
) {
    private val feed = ChannelFeed(place, read)
    private val pins = PinnedMessages(place, read)
    private val writer = MessageWriter(place.crewId, feed, pins, writes)
    private val own = MutableStateFlow(ChannelUiState(place.channelId, composer = ComposerState(draft)))
    val state: StateFlow<ChannelUiState> =
        combine(own, feed.state, pins.state) { own, feed, pins -> own.copy(feed = feed, pins = pins) }
            .stateIn(scope, SharingStarted.Eagerly, own.value)

    /** The newest message the server knows you read. */
    private var read = 0L

    /** What the rules held back when last looked; null before the first look. */
    private var stoppedByRules: Set<String>? = null

    init {
        scope.launch {
            feed.showStored()
            feed.load()
        }
        scope.launch { outbox.of(place).collect(::show) }
    }

    fun onEvent(event: ChannelEvent) {
        when (event) {
            is ChannelEvent.Typed -> compose { it.copy(draft = MessageBody.capped(event.text)) }
            ChannelEvent.Send -> send()
            ChannelEvent.PlainMessage ->
                compose { if (it.editing == null) it.copy(replyTo = null) else ComposerState() }
            is ChannelEvent.Retry -> outbox.retry(place, event.id)
            is ChannelEvent.Discard -> outbox.discard(place, event.id)
            ChannelEvent.LoadOlder -> scope.launch { feed.loadOlder() }
            ChannelEvent.Reload -> {
                scope.launch { feed.load() }
                scope.launch { pins.load() }
            }
            ChannelEvent.SeenNewest -> markRead()
            is ChannelEvent.OpenMenu -> own.update { it.copy(menuFor = event.message.id) }
            ChannelEvent.CloseMenu -> own.update { it.copy(menuFor = null) }
            is ChannelEvent.Act -> act(event.action, event.message)
            is ChannelEvent.React -> attempt { writer.toggle(event.message, event.reaction) }
            ChannelEvent.Yes -> answer()
            ChannelEvent.No -> own.update { it.copy(question = null) }
            is ChannelEvent.Report -> report(event)
            ChannelEvent.CloseReport -> own.update { it.copy(reporting = null) }
            ChannelEvent.ShowRules -> own.update { it.copy(rules = RulesState()) }
            ChannelEvent.AcceptRules -> acceptRules()
            ChannelEvent.CloseRules -> own.update { it.copy(rules = null) }
            ChannelEvent.ShowPins -> {
                pins.open()
                scope.launch { pins.load() }
            }
            ChannelEvent.ReloadPins -> scope.launch { pins.load() }
            ChannelEvent.ClosePins -> pins.close()
            ChannelEvent.ForgetError -> {
                own.update { it.copy(writeError = null) }
                feed.forgetError()
            }
        }
    }

    /** What the crew's stream says, whichever channel it speaks of. */
    fun onLive(event: CrewLiveEvent) {
        when (event) {
            CrewLiveEvent.Connected,
            CrewLiveEvent.Resync -> scope.launch { feed.load() }
            is CrewLiveEvent.Posted ->
                if (event.channelId == place.channelId && event.seq > feed.state.value.reached)
                    scope.launch { feed.catchUp() }
            is CrewLiveEvent.Changed -> scope.launch { feed.reread(event.messageId) }
            CrewLiveEvent.Channels,
            is CrewLiveEvent.Removed -> Unit
        }
    }

    /**
     * What you wrote and is still on its way. One the server has moves into the channel, and leaves the outbox. The
     * rules open by themselves when they stop a message, not for one that was waiting already.
     */
    private fun show(items: List<Outgoing>) {
        val sent = items.filter { it.progress is SendProgress.Sent }
        feed.merge(sent.map { (it.progress as SendProgress.Sent).message })
        val waiting = items - sent.toSet()
        val stopped = waiting.filter { it.progress == SendProgress.NeedsRules }.mapTo(mutableSetOf(), Outgoing::id)
        val isNew = stoppedByRules?.containsAll(stopped) == false
        stoppedByRules = stopped
        own.update { it.copy(outgoing = waiting, rules = if (isNew) it.rules ?: RulesState() else it.rules) }
        if (sent.isEmpty()) return
        outbox.taken(place, sent.mapTo(mutableSetOf(), Outgoing::id))
        // Somebody else's may have come just before it.
        scope.launch { feed.catchUp() }
    }

    private fun compose(change: (ComposerState) -> ComposerState) = own.update {
        it.copy(composer = change(it.composer))
    }

    private fun send() {
        val composer = own.value.composer
        if (!composer.canSend) return
        val body = composer.draft.trim()
        compose { ComposerState() }
        if (composer.editing == null) {
            outbox.post(place, body, composer.replyTo?.id)
        } else {
            attempt {
                writer.edit(composer.editing, body).also { error ->
                    // The words are not lost, unless others are being written already.
                    if (error != null) compose { if (it == ComposerState()) composer else it }
                }
            }
        }
    }

    private fun act(action: MessageAction, message: CrewMessage) {
        own.update { it.copy(menuFor = null) }
        when (action) {
            MessageAction.Reply ->
                compose { ComposerState(it.draft.takeIf { _ -> it.editing == null }.orEmpty(), message) }
            MessageAction.Edit -> compose { ComposerState(message.body, editing = message) }
            MessageAction.Pin -> attempt { writer.pin(message, on = true) }
            MessageAction.Unpin -> attempt { writer.pin(message, on = false) }
            MessageAction.Delete -> own.update { it.copy(question = MessageQuestion.Delete(message)) }
            MessageAction.Block -> own.update { it.copy(question = MessageQuestion.Block(message)) }
            MessageAction.Report -> own.update { it.copy(reporting = message) }
            // The screen's: the row of reactions, and the clipboard.
            MessageAction.React,
            MessageAction.Copy -> Unit
        }
    }

    private fun answer() {
        val question = own.value.question ?: return
        own.update { it.copy(question = null) }
        attempt {
            when (question) {
                is MessageQuestion.Delete -> writer.delete(question.message)
                is MessageQuestion.Block -> writer.block(question.message)
            }
        }
    }

    private fun report(event: ChannelEvent.Report) {
        val message = own.value.reporting ?: return
        own.update { it.copy(reporting = null) }
        attempt { writer.report(message, event.reason, event.note) }
    }

    private fun acceptRules() {
        if (own.value.rules?.isAccepting == true) return
        own.update { it.copy(rules = RulesState(isAccepting = true)) }
        scope.launch {
            val error = (outbox.acceptRules() as? Outcome.Err)?.error?.shown()
            own.update { it.copy(rules = error?.let { why -> RulesState(error = why) }) }
        }
    }

    /** Nobody asked for it, so a failure is not shown: the next message seen says it again. */
    private fun markRead() {
        val newest = feed.state.value.reached
        if (newest <= read) return
        val before = read
        read = newest
        scope.launch { if (writes.change.markRead(place, newest) is Outcome.Err && read == newest) read = before }
    }

    private fun attempt(write: suspend () -> AppError?) {
        scope.launch {
            val error = write()?.shown() ?: return@launch
            own.update { it.copy(writeError = error) }
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(place: ChannelPlace, draft: String, scope: CoroutineScope): ChannelStore
    }
}
