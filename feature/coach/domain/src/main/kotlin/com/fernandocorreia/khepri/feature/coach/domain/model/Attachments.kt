package com.fernandocorreia.khepri.feature.coach.domain.model

/** The largest file a message carries, as the server allows (iOS `ConversationStore.maxAttachmentBytes`). */
const val MAX_ATTACHMENT_BYTES: Long = 8L * 1024 * 1024

/** A file the person picked: a content [uri] with its display [name], reported [mimeType] and [size] in bytes. */
data class PickedFile(val uri: String, val name: String, val mimeType: String, val size: Long)
