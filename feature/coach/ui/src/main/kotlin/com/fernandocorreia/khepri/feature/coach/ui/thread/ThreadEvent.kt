package com.fernandocorreia.khepri.feature.coach.ui.thread

sealed interface ThreadEvent {
    data class ComposerChanged(val text: String) : ThreadEvent

    /** Sends the composer's words with the pending attachment, if any. */
    data object Send : ThreadEvent

    /** Stops the reply being written; what arrived stays. */
    data object Stop : ThreadEvent

    data class Decide(val approve: Boolean) : ThreadEvent

    /** Tapping the current answer clears it. */
    data class Rate(val messageId: String, val helpful: Boolean) : ThreadEvent

    /** A file from the picker: [photo] when it came from the photo picker (sent as a JPEG, as iOS does). */
    data class Attach(val uri: String, val photo: Boolean) : ThreadEvent

    /** The picker's file could not be read. */
    data object AttachFailed : ThreadEvent

    data object RemoveAttachment : ThreadEvent

    /** New chat: a conversation, or a reflection, in place of this one. */
    data class New(val reflection: Boolean) : ThreadEvent

    data object DismissNewChatError : ThreadEvent

    /** Pull to refresh, or Try Again on a failed first load. */
    data object Refresh : ThreadEvent

    /** The screen started (`LifecycleStartEffect`): back from the background. */
    data object Foreground : ThreadEvent

    /** The screen stopped: polling waits for the return. */
    data object Background : ThreadEvent
}

sealed interface ThreadEffect {
    /** A reply ended by itself, with nothing asked and nothing wrong: the header flashes "is done". */
    data object ReplyDone : ThreadEffect

    /** A New chat started: open it in place of this thread. */
    data class Open(val id: String) : ThreadEffect
}
