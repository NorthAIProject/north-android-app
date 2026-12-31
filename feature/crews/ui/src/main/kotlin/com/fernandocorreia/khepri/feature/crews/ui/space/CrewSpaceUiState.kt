package com.fernandocorreia.khepri.feature.crews.ui.space

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewChannel
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewRole
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewSpace
import com.fernandocorreia.khepri.feature.crews.ui.chat.ChannelEvent
import com.fernandocorreia.khepri.feature.crews.ui.chat.ChannelUiState
import java.time.ZonedDateTime

/** The two sides of a crew. */
enum class CrewHalf {
    Chat,
    Challenge,
}

/** Who reads, and when, in their own time zone. */
data class Reader(val id: String, val now: ZonedDateTime)

data class CrewSpaceUiState(
    /** What the crew was called where it was opened, until it is here itself. */
    val name: String,
    val reader: Reader,
    val half: CrewHalf = CrewHalf.Chat,
    val space: CrewSpace? = null,
    /** The open channel. */
    val chat: ChannelUiState? = null,
    val notifying: NotifyForm? = null,
    val error: AppError? = null,
    /** Somebody took you out, or the crew is no more. */
    val isGone: Boolean = false,
) {
    val title: String
        get() = space?.crew?.name ?: name

    val channel: CrewChannel?
        get() = space?.channel(chat?.channelId)

    val role: CrewRole
        get() = space?.myRole ?: CrewRole.Member

    val isQuiet: Boolean
        get() = space?.isQuiet(reader.now.toInstant()) == true

    /** Something waits in a channel that is not open. */
    val hasUnreadElsewhere: Boolean
        get() = space?.channels.orEmpty().any { it.id != chat?.channelId && it.unread > 0 }
}

sealed interface CrewSpaceEvent {
    data class Show(val half: CrewHalf) : CrewSpaceEvent

    data class OpenChannel(val id: String) : CrewSpaceEvent

    /** A link or a row for the crew that is open already, perhaps for one of its channels. */
    data class Reopened(val channelId: String?) : CrewSpaceEvent

    /** For the open channel. */
    data class Channel(val event: ChannelEvent) : CrewSpaceEvent

    data object ShowNotify : CrewSpaceEvent

    data class EditNotify(val change: (NotifyForm) -> NotifyForm) : CrewSpaceEvent

    data object SaveNotify : CrewSpaceEvent

    data object CloseNotify : CrewSpaceEvent

    data object Reload : CrewSpaceEvent

    data object ForgetError : CrewSpaceEvent

    /** Somebody looks at the page: the crew is followed until [Stopped]. */
    data object Started : CrewSpaceEvent

    data object Stopped : CrewSpaceEvent

    data object Back : CrewSpaceEvent
}
