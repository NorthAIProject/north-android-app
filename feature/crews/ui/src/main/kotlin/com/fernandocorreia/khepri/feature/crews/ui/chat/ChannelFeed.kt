package com.fernandocorreia.khepri.feature.crews.ui.chat

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.crews.domain.model.ChannelPlace
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewMessage
import com.fernandocorreia.khepri.feature.crews.domain.model.MessagePage
import com.fernandocorreia.khepri.feature.crews.domain.repository.PageCursor
import com.fernandocorreia.khepri.feature.crews.domain.usecase.ReadChannel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** A channel's messages as far as they were read, oldest first. */
data class FeedState(
    val messages: List<CrewMessage> = emptyList(),
    val hasOlder: Boolean = false,
    val isLoadingOlder: Boolean = false,
    /** The server has answered once. */
    val isLoaded: Boolean = false,
    /** The newest message up to which nothing is missing. One you sent may show beyond it. */
    val reached: Long = 0,
    /** Why the last read failed; the messages stay. */
    val error: AppError? = null,
)

/**
 * The reading half of iOS `CrewChatStore`. Live events are signals, never content: it reads again what they point at,
 * one read at a time, so signals that overlap can never double a row. Called from one thread.
 */
internal class ChannelFeed(private val place: ChannelPlace, private val read: ReadChannel) {
    private val mutable = MutableStateFlow(FeedState())
    val state: StateFlow<FeedState> = mutable.asStateFlow()

    private val loading = OneAtATime()
    private val catchingUp = OneAtATime()

    /** Moves on with each [load] that lands, so a page asked for before it can tell that it is stale. */
    private var generation = 0

    /** What was on disk, until the server answers: to be read, not acted on. */
    suspend fun showStored() {
        val stored = read.stored(place) ?: return
        mutable.update { if (it.isLoaded) it else it.copy(messages = stored.messages.with(it.messages)) }
    }

    /** Reads the newest page again, and as far back as was read before. */
    suspend fun load() = loading.run {
        val before = state.value.messages
        when (val page = read.backTo(before.firstOrNull()?.seq, place)) {
            is Outcome.Ok -> land(page.value, before)
            is Outcome.Err -> fail(page.error)
        }
    }

    /**
     * What was shown before the page was asked for is the page's to keep or drop: a message it leaves out was hidden,
     * or its author blocked, even if it was the newest. Only what arrived meanwhile survives it.
     */
    private fun land(page: MessagePage, before: List<CrewMessage>) {
        val known = before.mapTo(mutableSetOf(), CrewMessage::id)
        val top = page.messages.lastOrNull()?.seq ?: 0
        generation++
        mutable.update { now ->
            val arrived = now.messages.filter { it.seq > top && it.id !in known }
            now.copy(
                messages = page.messages.with(arrived),
                hasOlder = page.hasOlder,
                isLoaded = true,
                reached = top,
                error = null,
            )
        }
    }

    suspend fun loadOlder() {
        val oldest = state.value.messages.firstOrNull() ?: return
        if (!state.value.hasOlder || state.value.isLoadingOlder) return
        mutable.update { it.copy(isLoadingOlder = true) }
        val asked = generation
        when (val page = read.page(place, PageCursor.Before(oldest.seq))) {
            // A page from before a reload may bring back what the reload dropped, or leave a gap.
            is Outcome.Ok ->
                if (asked == generation) {
                    mutable.update {
                        val messages = it.messages.with(page.value.messages)
                        it.copy(messages = messages, hasOlder = page.value.hasOlder, error = null)
                    }
                }
            is Outcome.Err -> fail(page.error)
        }
        mutable.update { it.copy(isLoadingOlder = false) }
    }

    /** Reads on from where nothing is missing. Before the first answer that is nowhere, and the newest page is read. */
    suspend fun catchUp() = if (state.value.isLoaded) catchingUp.run(::readOn) else load()

    private suspend fun readOn() {
        do {
            val asked = generation
            val page = read.page(place, PageCursor.After(state.value.reached))
            if (page is Outcome.Err) fail(page.error)
            val isStale = asked != generation
            val messages = (page as? Outcome.Ok)?.value?.messages.orEmpty()
            if (!isStale) {
                merge(messages)
                mutable.update { it.copy(reached = maxOf(it.reached, messages.lastOrNull()?.seq ?: 0)) }
            }
            // A full page may not be the last one, and the server does not say.
        } while (page is Outcome.Ok && (isStale || messages.size >= MessagePage.SIZE))
    }

    /**
     * Reads one message again. One you may no longer see is gone, which is no error; one from before what was read
     * stays out, or the messages between would seem not to exist.
     */
    suspend fun reread(id: String) {
        when (val answer = read.message(place, id)) {
            is Outcome.Ok -> if (state.value.covers(answer.value)) merge(listOf(answer.value))
            is Outcome.Err -> if (answer.error is AppError.NotFound) drop { it.id == id } else fail(answer.error)
        }
    }

    /**
     * Puts [incoming] in its place, over what it replaces. The stream speaks of the whole crew: other channels' are
     * left.
     */
    fun merge(incoming: List<CrewMessage>) {
        val ours = incoming.filter { it.channelId == null || it.channelId == place.channelId }
        if (ours.isNotEmpty()) mutable.update { it.copy(messages = it.messages.with(ours)) }
    }

    fun drop(which: (CrewMessage) -> Boolean) = mutable.update { it.copy(messages = it.messages.filterNot(which)) }

    fun forgetError() = mutable.update { it.copy(error = null) }

    private fun fail(error: AppError) = mutable.update { it.copy(error = error) }
}

private fun FeedState.covers(message: CrewMessage): Boolean {
    if (messages.any { it.id == message.id }) return true
    val oldest = messages.firstOrNull()?.seq ?: reached
    return isLoaded && (!hasOlder || message.seq >= oldest)
}

/** Somebody reading history keeps their place: the pages before the newest are read too, as far as [oldest]. */
private suspend fun ReadChannel.backTo(oldest: Long?, place: ChannelPlace): Outcome<MessagePage> {
    val newest = page(place, PageCursor.Newest)
    var page = (newest as? Outcome.Ok)?.value ?: return newest
    while (page.leavesOut(oldest)) {
        val older = page(place, PageCursor.Before(page.messages.first().seq)) as? Outcome.Ok ?: break
        page = MessagePage(older.value.messages + page.messages, older.value.hasOlder)
    }
    return Outcome.Ok(page)
}

private fun MessagePage.leavesOut(seq: Long?): Boolean {
    val first = messages.firstOrNull()?.seq ?: return false
    return hasOlder && seq != null && first > seq
}

/** The later of two with the same id wins; then by their place in the channel. */
private fun List<CrewMessage>.with(incoming: List<CrewMessage>): List<CrewMessage> =
    (this + incoming).associateBy(CrewMessage::id).values.sortedBy(CrewMessage::seq)
