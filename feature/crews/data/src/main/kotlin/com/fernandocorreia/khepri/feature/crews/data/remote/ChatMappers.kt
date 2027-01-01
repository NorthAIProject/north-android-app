package com.fernandocorreia.khepri.feature.crews.data.remote

import com.fernandocorreia.khepri.core.api.model.CrewChannelDto
import com.fernandocorreia.khepri.core.api.model.CrewMessageDto
import com.fernandocorreia.khepri.core.api.model.CrewMessagePageDto
import com.fernandocorreia.khepri.core.api.model.CrewPersonDto
import com.fernandocorreia.khepri.core.api.model.CrewQuoteDto
import com.fernandocorreia.khepri.core.api.model.CrewReactionDto
import com.fernandocorreia.khepri.core.api.model.CrewSpaceDto
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewChannel
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewMessage
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewRole
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewSpace
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageAuthor
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageKind
import com.fernandocorreia.khepri.feature.crews.domain.model.MessagePage
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageQuote
import com.fernandocorreia.khepri.feature.crews.domain.model.NotifyLevel
import com.fernandocorreia.khepri.feature.crews.domain.model.Reaction
import com.fernandocorreia.khepri.feature.crews.domain.model.ReactionCount

private const val TEXT = "text"

internal fun CrewSpaceDto.toSpace() =
    CrewSpace(
        crew = crew.toCrew(),
        myRole =
            when (myRole) {
                "owner" -> CrewRole.Owner
                "admin" -> CrewRole.Admin
                else -> CrewRole.Member
            },
        notify = NotifyLevel.entries.firstOrNull { it.key == notify } ?: NotifyLevel.All,
        mutedUntil = mutedUntil,
        channels = channels.orEmpty().filter { it.kind == TEXT }.map { it.toChannel() },
    )

internal val NotifyLevel.key: String
    get() =
        when (this) {
            NotifyLevel.All -> "all"
            NotifyLevel.Mentions -> "mentions"
            NotifyLevel.Nothing -> "none"
        }

private fun CrewChannelDto.toChannel() =
    CrewChannel(id, name.orEmpty(), isDefault = default == true, unread = unread ?: 0, mentions = mentions ?: 0)

internal fun CrewMessagePageDto.toPage() = MessagePage(messages.map { it.toMessage() }, hasOlder = hasMore == true)

internal fun CrewMessageDto.toMessage() =
    CrewMessage(
        id = id,
        seq = seq ?: 0,
        channelId = channelId,
        kind =
            when (kind) {
                TEXT -> MessageKind.Text
                "system" -> MessageKind.System
                else -> MessageKind.Unknown
            },
        body = body.orEmpty(),
        author = author?.toAuthor(),
        replyTo = replyTo?.toQuote(),
        mentionsMe = mentionsMe == true,
        reactions = reactions.orEmpty().mapNotNull { it.toCount() },
        isPinned = pinned == true,
        isEdited = edited == true,
        isDeleted = deleted == true,
        sentAt = createdAt,
    )

private fun CrewPersonDto.toAuthor() = MessageAuthor(id, name ?: handle.orEmpty())

private fun CrewQuoteDto.toQuote() =
    MessageQuote(authorName.orEmpty(), excerpt.orEmpty(), isAvailable = unavailable != true)

/** Null for a reaction this version does not know, and for one nobody gives any more. */
private fun CrewReactionDto.toCount(): ReactionCount? =
    Reaction.of(emoji)?.takeIf { count > 0 }?.let { ReactionCount(it, count, isMine = mine == true) }
