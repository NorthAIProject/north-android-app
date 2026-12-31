package com.fernandocorreia.khepri.feature.crews.ui.chat

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewMessage
import com.fernandocorreia.khepri.feature.crews.domain.model.Reaction
import com.fernandocorreia.khepri.feature.crews.domain.model.ReportReason
import com.fernandocorreia.khepri.feature.crews.domain.usecase.BlockMember
import com.fernandocorreia.khepri.feature.crews.domain.usecase.ChangeMessage
import javax.inject.Inject

/** What changes messages that are in a channel already. */
class ChannelWrites @Inject constructor(internal val change: ChangeMessage, internal val block: BlockMember)

/**
 * The writing half of iOS `CrewChatStore`: each change shows in the [feed] and the [pins], and answers why it failed.
 */
internal class MessageWriter(
    private val crewId: String,
    private val feed: ChannelFeed,
    private val pins: PinnedMessages,
    private val writes: ChannelWrites,
) {
    private val change = writes.change

    /** Reactions on their way, so a double tap is one. */
    private val reacting = mutableSetOf<Pair<String, Reaction>>()

    suspend fun edit(message: CrewMessage, body: String): AppError? =
        when (val answer = change.edit(crewId, message.id, body)) {
            is Outcome.Ok -> null.also { feed.merge(listOf(answer.value)) }
            is Outcome.Err -> answer.error
        }

    suspend fun delete(message: CrewMessage): AppError? = change.delete(crewId, message.id).thenReread(message)

    suspend fun pin(message: CrewMessage, on: Boolean): AppError? =
        change.pin(crewId, message.id, on).thenReread(message)

    suspend fun toggle(message: CrewMessage, reaction: Reaction): AppError? {
        val tap = message.id to reaction
        if (!reacting.add(tap)) return null
        return try {
            val isMine = message.reactions.any { it.reaction == reaction && it.isMine }
            change.react(crewId, message.id, reaction, on = !isMine).thenReread(message)
        } finally {
            reacting -= tap
        }
    }

    /** Gone at once; back only if the report fails, and only where it was. An older pin was not here to begin with. */
    suspend fun report(message: CrewMessage, reason: ReportReason, note: String): AppError? {
        val shown = feed.state.value.messages.any { it.id == message.id }
        feed.drop { it.id == message.id }
        pins.drop { it.id == message.id }
        val answer = change.report(crewId, message.id, reason, note)
        // Read again: a page asked for before the report may have brought it back, and others may quote it.
        if (answer is Outcome.Ok) feed.load() else if (shown) feed.merge(listOf(message))
        pins.load()
        return (answer as? Outcome.Err)?.error
    }

    suspend fun block(message: CrewMessage): AppError? {
        val author = message.author?.id ?: return null
        val answer = writes.block(author)
        if (answer is Outcome.Ok) {
            // Theirs go at once; reading again catches what else the block hides.
            feed.drop { it.author?.id == author }
            pins.drop { it.author?.id == author }
            feed.load()
            pins.load()
        }
        return (answer as? Outcome.Err)?.error
    }

    private suspend fun Outcome<Unit>.thenReread(message: CrewMessage): AppError? =
        when (this) {
            is Outcome.Ok -> null.also { feed.reread(message.id) }
            is Outcome.Err -> error
        }
}
