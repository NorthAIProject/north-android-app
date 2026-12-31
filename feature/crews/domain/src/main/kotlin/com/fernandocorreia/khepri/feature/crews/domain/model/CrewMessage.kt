package com.fernandocorreia.khepri.feature.crews.domain.model

import java.time.Instant

enum class MessageKind {
    Text,

    /** The crew's own words, by nobody. */
    System,

    /** A later version's: the row says so rather than guess. */
    Unknown,
}

/** Who wrote a message. [name] is their handle when they gave no name. */
data class MessageAuthor(val id: String, val name: String)

/** The message a reply answers. Not [isAvailable] when it is deleted, hidden, or by somebody blocked. */
data class MessageQuote(val authorName: String, val excerpt: String, val isAvailable: Boolean)

/** The crew's reactions, in the server's order. */
enum class Reaction(val key: String, val glyph: String) {
    Fire("fire", "🔥"),
    Muscle("muscle", "💪"),
    Clap("clap", "👏"),
    Heart("heart", "❤️"),
    Laugh("laugh", "😂"),
    Hundred("hundred", "💯"),
    Trophy("trophy", "🏆"),
    Eyes("eyes", "👀");

    companion object {
        fun of(key: String): Reaction? = entries.firstOrNull { it.key == key }
    }
}

data class ReactionCount(val reaction: Reaction, val count: Int, val isMine: Boolean)

/** One message of a channel, as you may see it. [seq] orders a channel and is its cursor. */
data class CrewMessage(
    val id: String,
    val seq: Long,
    /** Null when the server does not say. */
    val channelId: String?,
    val kind: MessageKind,
    val body: String,
    val author: MessageAuthor?,
    val replyTo: MessageQuote? = null,
    val mentionsMe: Boolean = false,
    val reactions: List<ReactionCount> = emptyList(),
    val isPinned: Boolean = false,
    val isEdited: Boolean = false,
    val isDeleted: Boolean = false,
    val sentAt: Instant? = null,
)

/** A run of a channel, oldest first. [hasOlder] is only told of a page asked for without a cursor or before one. */
data class MessagePage(val messages: List<CrewMessage>, val hasOlder: Boolean) {
    companion object {
        /** A page as long as this may not be the last one. */
        const val SIZE: Int = 50
    }
}

/** What is posted. [clientId] is made once per message: the same one again is the same message. */
data class NewMessage(val clientId: String, val body: String, val replyToId: String?)

/** Why a message is reported, in the web's order. */
enum class ReportReason(val key: String) {
    Spam("spam"),
    Harassment("harassment"),
    Hate("hate"),
    Sexual("sexual"),
    Violence("violence"),
    SelfHarm("self_harm"),
    Other("other"),
}
