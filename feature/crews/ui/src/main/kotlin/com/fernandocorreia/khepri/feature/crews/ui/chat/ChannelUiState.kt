package com.fernandocorreia.khepri.feature.crews.ui.chat

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewMessage
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageAction
import com.fernandocorreia.khepri.feature.crews.domain.model.Outgoing
import com.fernandocorreia.khepri.feature.crews.domain.model.Reaction
import com.fernandocorreia.khepri.feature.crews.domain.model.ReportReason

/** What is asked before it is done. */
sealed interface MessageQuestion {
    val message: CrewMessage

    data class Delete(override val message: CrewMessage) : MessageQuestion

    data class Block(override val message: CrewMessage) : MessageQuestion
}

/** The crew rules, while they are shown. */
data class RulesState(val isAccepting: Boolean = false, val error: AppError? = null)

/** What you are writing. At most one of [replyTo] and [editing] is there. */
data class ComposerState(
    val draft: String = "",
    val replyTo: CrewMessage? = null,
    val editing: CrewMessage? = null,
) {
    val canSend: Boolean
        get() = draft.isNotBlank()
}

/** One open channel. */
data class ChannelUiState(
    val channelId: String,
    val feed: FeedState = FeedState(),
    /** Yours, not in the channel yet. */
    val outgoing: List<Outgoing> = emptyList(),
    val composer: ComposerState = ComposerState(),
    /** The message whose menu is open. */
    val menuFor: String? = null,
    val question: MessageQuestion? = null,
    val reporting: CrewMessage? = null,
    val rules: RulesState? = null,
    /** Null while they are not looked at. */
    val pins: PinsState? = null,
    val writeError: AppError? = null,
) {
    /** As it is now, not as it was when the menu opened; null once it is gone. */
    val menu: CrewMessage?
        get() = menuFor?.let { id -> feed.messages.firstOrNull { it.id == id } }

    val error: AppError?
        get() = writeError ?: feed.error

    val isEmpty: Boolean
        get() = feed.messages.isEmpty() && outgoing.isEmpty()
}

sealed interface ChannelEvent {
    data class Typed(val text: String) : ChannelEvent

    data object Send : ChannelEvent

    /** Neither a reply nor an edit after all. */
    data object PlainMessage : ChannelEvent

    data class Retry(val id: String) : ChannelEvent

    data class Discard(val id: String) : ChannelEvent

    data object LoadOlder : ChannelEvent

    data object Reload : ChannelEvent

    /** The newest message is on screen, with somebody there to read it. */
    data object SeenNewest : ChannelEvent

    data class OpenMenu(val message: CrewMessage) : ChannelEvent

    data object CloseMenu : ChannelEvent

    data class Act(val action: MessageAction, val message: CrewMessage) : ChannelEvent

    data class React(val reaction: Reaction, val message: CrewMessage) : ChannelEvent

    data object Yes : ChannelEvent

    data object No : ChannelEvent

    data class Report(val reason: ReportReason, val note: String) : ChannelEvent

    data object CloseReport : ChannelEvent

    data object ShowRules : ChannelEvent

    data object AcceptRules : ChannelEvent

    data object CloseRules : ChannelEvent

    data object ShowPins : ChannelEvent

    data object ReloadPins : ChannelEvent

    data object ClosePins : ChannelEvent

    data object ForgetError : ChannelEvent
}
