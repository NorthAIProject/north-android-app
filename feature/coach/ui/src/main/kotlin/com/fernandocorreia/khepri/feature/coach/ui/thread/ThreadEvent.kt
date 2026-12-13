package com.fernandocorreia.khepri.feature.coach.ui.thread

import com.fernandocorreia.khepri.feature.coach.domain.model.PickedFile

sealed interface ThreadEvent {
    data class ComposerChanged(val text: String) : ThreadEvent

    /** Sends the composer's words with the pending attachment, if any. */
    data object Send : ThreadEvent

    /** Stops the reply being written; what arrived stays. */
    data object Stop : ThreadEvent

    data class Decide(val approve: Boolean) : ThreadEvent

    /** Tapping the current answer clears it. */
    data class Rate(val messageId: String, val helpful: Boolean) : ThreadEvent

    data class Attach(val file: PickedFile) : ThreadEvent

    /** The picker's file could not be read. */
    data object AttachFailed : ThreadEvent

    data object RemoveAttachment : ThreadEvent

    /** Pull to refresh, or Try Again on a failed first load. */
    data object Refresh : ThreadEvent

    /** The screen started (`LifecycleStartEffect`): back from the background. */
    data object Foreground : ThreadEvent

    /** The screen stopped: polling waits for the return. */
    data object Background : ThreadEvent
}
