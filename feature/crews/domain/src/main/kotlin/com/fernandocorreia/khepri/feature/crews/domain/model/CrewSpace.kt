package com.fernandocorreia.khepri.feature.crews.domain.model

import com.fernandocorreia.khepri.core.model.AppError
import java.time.Instant

/** What you are in a crew. A role this version does not know is a plain member's. */
enum class CrewRole {
    Owner,
    Admin,
    Member;

    /** Pins anything and deletes anybody's message. */
    val canManage: Boolean
        get() = this != Member
}

/** Which of a crew's messages notify you. */
enum class NotifyLevel {
    All,
    Mentions,
    Nothing,
}

/** One of a crew's text channels. [mentions] of the [unread] are for you. */
data class CrewChannel(
    val id: String,
    val name: String,
    val isDefault: Boolean = false,
    val unread: Int = 0,
    val mentions: Int = 0,
)

/** A crew as its chat shows it to you. [channels] holds only kinds this version knows. */
data class CrewSpace(
    val crew: Crew,
    val myRole: CrewRole,
    val notify: NotifyLevel,
    val mutedUntil: Instant?,
    val channels: List<CrewChannel>,
) {
    /** Without case: a link may spell the id its own way. */
    fun channel(id: String?): CrewChannel? = channels.firstOrNull { it.id.equals(id, ignoreCase = true) }

    /** Where the crew opens when nothing says otherwise. */
    val firstChannel: CrewChannel?
        get() = channels.firstOrNull(CrewChannel::isDefault) ?: channels.firstOrNull()

    fun isQuiet(now: Instant): Boolean = notify == NotifyLevel.Nothing || mutedUntil?.isAfter(now) == true
}

/** What the crew's live stream says. A signal, never content: read again what it points at. */
sealed interface CrewLiveEvent {
    /** Every connection, the first too. Nothing is replayed, so whatever is open is read again. */
    data object Connected : CrewLiveEvent

    data class Posted(val channelId: String, val seq: Long) : CrewLiveEvent

    data class Changed(val messageId: String) : CrewLiveEvent

    /** The channels or the members. */
    data object Channels : CrewLiveEvent

    /** Null when the server refused the stream: you are out, or the crew is no more. */
    data class Removed(val personId: String?) : CrewLiveEvent {
        /** Whether [account] is the one who is out. */
        fun isAbout(account: String?): Boolean = personId == null || personId == account
    }

    data object Resync : CrewLiveEvent
}

/** A crew you are not in does not exist, or is not yours to see. */
val AppError.closesCrew: Boolean
    get() = this is AppError.NotFound || this is AppError.Refused
