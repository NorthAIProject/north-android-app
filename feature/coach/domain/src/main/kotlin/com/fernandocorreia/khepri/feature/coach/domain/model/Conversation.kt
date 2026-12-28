package com.fernandocorreia.khepri.feature.coach.domain.model

import com.fernandocorreia.khepri.core.model.MealEstimate
import java.time.Instant

/** A kind this build does not know reads as a chat. */
enum class ConversationKind {
    Chat,
    Reflection,
}

data class ConversationSummary(
    val id: String,
    val title: String,
    val kind: ConversationKind,
    val ended: Boolean,
    val updatedAt: Instant,
)

/** A role this build does not know reads as the coach's. */
enum class Role {
    User,
    Coach,
}

/** A file on a message. [isImage] is the server's `kind == "image"`; any other kind is a file. */
data class Attachment(val mediaId: String, val isImage: Boolean, val mimeType: String, val name: String)

/** [exercises] are catalog slugs the reply looked up; [helpful] is the person's rating, null when unrated. */
data class ChatMessage(
    val id: String,
    val role: Role,
    val text: String,
    val attachments: List<Attachment>,
    val exercises: List<String>,
    val helpful: Boolean?,
    val createdAt: Instant,
)

/** [meal] is the plate a call would log, read off a photo. */
data class ApprovalCall(val name: String, val summary: String, val meal: MealEstimate? = null)

/** The coach asks before it changes anything: [calls] wait for Allow or Not Now on [messageId]. */
data class ToolApproval(val messageId: String, val calls: List<ApprovalCall>) {
    /**
     * Only plates are proposed. Such an approval does not stop the conversation: a plate is corrected by saying what is
     * off, and the server withdraws the approval once a message follows it.
     */
    val isMeal: Boolean
        get() = calls.isNotEmpty() && calls.all { it.meal != null }
}

/**
 * One page of a conversation, oldest message first. [nextBefore] fetches the page before it; [awaitingResume] means an
 * approval was answered and the reply is owed (call resume).
 */
data class ConversationDetail(
    val conversation: ConversationSummary,
    val messages: List<ChatMessage>,
    val nextBefore: String?,
    val pendingApproval: ToolApproval?,
    val awaitingResume: Boolean,
)
