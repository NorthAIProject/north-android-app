package com.fernandocorreia.khepri.feature.coach.ui.thread

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.feature.coach.domain.model.Attachment
import com.fernandocorreia.khepri.feature.coach.domain.model.ChatMessage
import com.fernandocorreia.khepri.feature.coach.domain.model.CoachEvent
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationDetail
import com.fernandocorreia.khepri.feature.coach.domain.model.ExerciseSummary
import com.fernandocorreia.khepri.feature.coach.domain.model.Role
import com.fernandocorreia.khepri.feature.coach.domain.model.ToolApproval
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

sealed interface ThreadPhase {
    /** Before the server's first answer; a cached page may already show, but nothing can be sent or allowed. */
    data object Loading : ThreadPhase

    data object Ready : ThreadPhase

    /** The coach is writing. */
    data object Replying : ThreadPhase

    /** The first load failed with nothing to show. */
    data class Failed(val error: AppError) : ThreadPhase
}

/** One message as the thread shows it: stored history, plus the reply still arriving (iOS `DisplayMessage`). */
data class DisplayMessage(
    val id: String,
    val role: Role,
    val text: String,
    val exercises: List<String> = emptyList(),
    val attachments: List<Attachment> = emptyList(),
    val helpful: Boolean? = null,
    val streaming: Boolean = false,
    /** Has a server id, so it can be rated. */
    val stored: Boolean = true,
)

/** An exercise card's content beyond its slug. */
sealed interface ExerciseCard {
    data class Found(val exercise: ExerciseSummary) : ExerciseCard

    /** The lookup failed: the card shows the movement's name from its slug. */
    data object Plain : ExerciseCard
}

/** Why the last reply failed, shown under the thread, apart from the messages. */
sealed interface ReplyProblem {
    /** The coach's own words, from the stream's `error` event. */
    data class Said(val message: String) : ReplyProblem

    data class Failed(val error: AppError) : ReplyProblem
}

/** Why a file could not be attached, said under the composer. */
sealed interface AttachmentProblem {
    /** Over 8 MB; nothing was sent. */
    data object TooLarge : AttachmentProblem

    /** The server has no attachment route yet (404/405): "Attachments aren't available yet." */
    data object Unavailable : AttachmentProblem

    /** The picker's file could not be read. */
    data object Unreadable : AttachmentProblem

    /** The server's own words for a file it will not take. */
    data class Refused(val message: String) : AttachmentProblem

    data class Failed(val error: AppError) : AttachmentProblem
}

/** What the server owes after the app stopped listening. */
enum class Owed {
    /** A reply, cut off or not yet written. */
    Reply,

    /** Approved tools still running, then their reply. */
    Decision,
}

/** The page shown was fetched at [fetchedAt] and the last load failed ([offline]: no connection). */
data class ThreadStaleness(val offline: Boolean, val fetchedAt: Instant, val today: LocalDate, val zone: ZoneId)

/**
 * One conversation (iOS `ConversationStore`). [owed] is set while the coach is still working on something the app
 * stopped hearing; [replyNote] says gently that a reply did not arrive after a minute of asking. [loadError] is a
 * failed load over a page already shown; [refreshing] while a pull waits.
 */
data class ThreadUiState(
    val title: String = "",
    val phase: ThreadPhase = ThreadPhase.Loading,
    val messages: List<DisplayMessage> = emptyList(),
    val pendingApproval: ToolApproval? = null,
    val deciding: Boolean = false,
    val replyError: ReplyProblem? = null,
    val replyNote: Boolean = false,
    val ended: Boolean = false,
    val owed: Owed? = null,
    val attachment: Attachment? = null,
    val uploadingName: String? = null,
    /** A picked file is being read (a photo prepared) before it uploads. */
    val preparing: Boolean = false,
    val attachmentError: AttachmentProblem? = null,
    val composer: String = "",
    /** When the page on screen was fetched (the cache's time for a cached page). */
    val shownAt: Instant? = null,
    val stale: ThreadStaleness? = null,
    val refreshing: Boolean = false,
    /** What each exercise card shows, by slug; a slug not here is still being looked up. */
    val exercises: Map<String, ExerciseCard> = emptyMap(),
) {
    val awaitingReply: Boolean
        get() = owed != null

    val uploading: Boolean
        get() = preparing || uploadingName != null

    val canSend: Boolean
        get() = phase == ThreadPhase.Ready && pendingApproval == null && !ended && owed == null

    /** A reply that reached `done` asked nothing and failed in nothing: the header may say it is done. */
    val earnsDone: Boolean
        get() = pendingApproval == null && replyError == null

    /** A message needs words or an uploaded file, and waits for one still uploading. */
    val canSendMessage: Boolean
        get() = canSend && !uploading && (composer.isNotBlank() || attachment != null)
}

internal fun ChatMessage.toDisplay() =
    DisplayMessage(
        id = id,
        role = role,
        text = text,
        exercises = exercises,
        attachments = attachments,
        helpful = helpful,
    )

/** The conversation as the server stores it, replacing whatever the screen pieced together from a stream. */
internal fun ThreadUiState.showing(detail: ConversationDetail): ThreadUiState =
    copy(
        title = detail.conversation.title,
        ended = detail.conversation.ended,
        messages = detail.messages.map { it.toDisplay() },
        pendingApproval = detail.pendingApproval,
    )

/** The connection was cut while the server still owed [what]: the coach shows as still working, not failed. */
internal fun ThreadUiState.interrupted(what: Owed): ThreadUiState =
    copy(owed = what, replyError = null, replyNote = false)

internal fun ThreadUiState.applying(event: CoachEvent, replyId: String): ThreadUiState {
    fun reply(change: (DisplayMessage) -> DisplayMessage) =
        copy(messages = messages.map { if (it.id == replyId) change(it) else it })
    return when (event) {
        is CoachEvent.Token -> reply { it.copy(text = it.text + event.text) }
        is CoachEvent.Exercises -> reply { it.copy(exercises = event.slugs) }
        is CoachEvent.Approval -> copy(pendingApproval = event.approval)
        is CoachEvent.Failed -> copy(replyError = ReplyProblem.Said(event.message))
        is CoachEvent.Done -> event.messageId?.let { id -> reply { it.copy(id = id, stored = true) } } ?: this
        CoachEvent.Working -> this
    }
}

/** A turn that stopped to ask, or failed before a word, leaves no empty bubble behind. */
internal fun ThreadUiState.finishingReply(replyId: String?): ThreadUiState =
    copy(
        phase = ThreadPhase.Ready,
        messages =
            messages.mapNotNull { message ->
                when {
                    message.id != replyId -> message
                    message.text.isEmpty() && message.exercises.isEmpty() -> null
                    else -> message.copy(streaming = false)
                }
            },
    )

internal fun ThreadUiState.withoutAttachment(): ThreadUiState =
    copy(attachment = null, uploadingName = null, preparing = false, attachmentError = null)

/** An old server has no upload route (404/405): the generic "could not be found" would read as the thread gone. */
internal fun AppError.toAttachmentProblem(): AttachmentProblem =
    when {
        this is AppError.NotFound || (this is AppError.Server && status == HTTP_METHOD_NOT_ALLOWED) ->
            AttachmentProblem.Unavailable
        // A picker that could not say the size skips the local check; the server's limit is the same 8 MB.
        this is AppError.Server && status == HTTP_PAYLOAD_TOO_LARGE -> AttachmentProblem.TooLarge
        this is AppError.FieldValidation -> AttachmentProblem.Refused(fields["file"] ?: fields["attachment"] ?: message)
        else -> AttachmentProblem.Failed(this)
    }

private const val HTTP_METHOD_NOT_ALLOWED = 405
private const val HTTP_PAYLOAD_TOO_LARGE = 413

/** [detail] as just fetched: the page shown is current, so no staleness line. */
internal fun ThreadUiState.fresh(detail: ConversationDetail, clock: Clock): ThreadUiState =
    showing(detail).copy(shownAt = clock.instant(), stale = null)

/** "Offline, showing 23:10": when the page on screen was fetched, after a load that failed with [error]. */
internal fun ThreadUiState.staleAfter(error: AppError, clock: Clock): ThreadUiState =
    copy(
        stale =
            shownAt?.let {
                ThreadStaleness(
                    error is AppError.Network,
                    it,
                    clock.instant().atZone(clock.zone).toLocalDate(),
                    clock.zone,
                )
            }
    )
