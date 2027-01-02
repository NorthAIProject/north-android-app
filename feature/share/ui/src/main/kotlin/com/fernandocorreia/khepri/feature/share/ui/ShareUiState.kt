package com.fernandocorreia.khepri.feature.share.ui

import com.fernandocorreia.khepri.core.common.SessionOutlook
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.capture.CaptureEvent
import com.fernandocorreia.khepri.core.ui.capture.CaptureUiState
import com.fernandocorreia.khepri.feature.share.domain.model.SharedItem

/** [item] is null until the window has been told what was shared. */
data class ShareUiState(
    val item: SharedItem? = null,
    val outlook: SessionOutlook = SessionOutlook.Reading,
    /** The session is taking long to be read. It is still being read, so there is nothing to try again. */
    val isSlow: Boolean = false,
    val title: String = "",
    val why: String = "",
    val saving: ShareTo? = null,
    val error: AppError? = null,
    /** The sentence being logged, once that was chosen over keeping it. */
    val capture: CaptureUiState? = null,
    val end: ShareEnd? = null,
) {
    /** The server refused to read the sentence: the account has not allowed AI data sharing. */
    val asksConsent: Boolean
        get() = (capture?.error as? AppError.Refused)?.code == CONSENT_REQUIRED

    /** Closing now would leave the person without the answer. What was sent is saved all the same. */
    val isBusy: Boolean
        get() = saving != null || capture?.step != null

    /** A note is found by its title. The inbox has none. */
    val canSaveToKnowledge: Boolean
        get() = saving == null && title.isNotBlank()

    private companion object {
        const val CONSENT_REQUIRED = "ai_consent_required"
    }
}

enum class ShareTo {
    Knowledge,
    Inbox,
}

/** What became of it. The window says so, and closes by itself when all of it [isWhole]. */
sealed interface ShareEnd {
    val isWhole: Boolean

    data class Saved(val to: ShareTo) : ShareEnd {
        override val isWhole = true
    }

    data class Logged(val count: Int, val failed: Int) : ShareEnd {
        override val isWhole = failed == 0
    }
}

sealed interface ShareEvent {
    data class Title(val text: String) : ShareEvent

    data class Why(val text: String) : ShareEvent

    /** [why] is the whole line to write, in the app's language, or null without a reason. */
    data class Save(val to: ShareTo, val why: String?) : ShareEvent

    data object LogInstead : ShareEvent

    /** From the sentence back to keeping it. */
    data object KeepInstead : ShareEvent

    data class Capture(val event: CaptureEvent) : ShareEvent
}
