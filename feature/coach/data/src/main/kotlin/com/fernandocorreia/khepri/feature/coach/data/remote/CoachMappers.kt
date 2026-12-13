package com.fernandocorreia.khepri.feature.coach.data.remote

import com.fernandocorreia.khepri.core.api.model.ApprovalDto
import com.fernandocorreia.khepri.core.api.model.ChatAttachmentDto
import com.fernandocorreia.khepri.core.api.model.ChatMessageDto
import com.fernandocorreia.khepri.core.api.model.ConversationDetailDto
import com.fernandocorreia.khepri.core.api.model.ConversationListDto
import com.fernandocorreia.khepri.core.api.model.ConversationSummaryDto
import com.fernandocorreia.khepri.core.api.model.ExerciseDetailDto
import com.fernandocorreia.khepri.core.api.model.ReplyRequestDto
import com.fernandocorreia.khepri.core.api.model.StartConversationRequestDto
import com.fernandocorreia.khepri.feature.coach.domain.model.ApprovalCall
import com.fernandocorreia.khepri.feature.coach.domain.model.Attachment
import com.fernandocorreia.khepri.feature.coach.domain.model.ChatMessage
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationDetail
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationKind
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationSummary
import com.fernandocorreia.khepri.feature.coach.domain.model.ExerciseSummary
import com.fernandocorreia.khepri.feature.coach.domain.model.Role
import com.fernandocorreia.khepri.feature.coach.domain.model.ToolApproval

internal fun ConversationListDto.toConversations(): List<ConversationSummary> = conversations.map { it.toSummary() }

internal fun ConversationSummaryDto.toSummary() =
    ConversationSummary(
        id = id,
        title = title,
        kind =
            if (kind == ConversationSummaryDto.Kind.REFLECTION) ConversationKind.Reflection else ConversationKind.Chat,
        ended = ended,
        updatedAt = updatedAt,
    )

internal fun ConversationDetailDto.toDetail() =
    ConversationDetail(
        conversation = conversation.toSummary(),
        messages = messages.map { it.toMessage() },
        nextBefore = nextBefore,
        pendingApproval = pendingApproval?.toApproval(),
        awaitingResume = awaitingResume,
    )

internal fun ChatMessageDto.toMessage() =
    ChatMessage(
        id = id,
        role = if (role == ChatMessageDto.Role.USER) Role.User else Role.Coach,
        text = text,
        attachments = attachments.map { it.toAttachment() },
        exercises = exercises,
        helpful = helpful,
        createdAt = createdAt,
    )

/** `kind` is an open string: anything but "image" is a file. */
internal fun ChatAttachmentDto.toAttachment() =
    Attachment(mediaId = mediaId, isImage = kind == "image", mimeType = mimeType, name = name)

internal fun ApprovalDto.toApproval() =
    ToolApproval(messageId = messageId, calls = calls.map { ApprovalCall(name = it.name, summary = it.summary) })

internal fun ConversationKind.toRequest() =
    StartConversationRequestDto(
        kind =
            when (this) {
                ConversationKind.Chat -> StartConversationRequestDto.Kind.CHAT
                ConversationKind.Reflection -> StartConversationRequestDto.Kind.REFLECTION
            }
    )

/** iOS never sends `begin`. */
internal fun replyRequest(text: String, mediaId: String?) = ReplyRequestDto(text = text, mediaId = mediaId)

internal fun ExerciseDetailDto.toExercise() =
    ExerciseSummary(slug = slug, name = name, primaryMuscles = primaryMuscles, secondaryMuscles = secondaryMuscles)
