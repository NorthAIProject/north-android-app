package com.fernandocorreia.khepri.feature.coach.domain.model

/** The largest file a message carries, as the server allows (iOS `ConversationStore.maxAttachmentBytes`). */
const val MAX_ATTACHMENT_BYTES: Long = 8L * 1024 * 1024

/** A file the person picked: a content [uri] with its display [name], reported [mimeType] and [size] in bytes. */
data class PickedFile(val uri: String, val name: String, val mimeType: String, val size: Long)

/** Why an attachment did not go up, said under the composer. */
enum class AttachmentError {
    /** Over [MAX_ATTACHMENT_BYTES]; nothing was sent. */
    TooLarge,

    /** The server has no attachment route yet (404/405). */
    Unavailable,

    /** The picker's file could not be read. */
    Unreadable,

    /** The server refused the file (its type, or 413). */
    Refused,
}
