package com.fernandocorreia.khepri.feature.coach.ui.quick

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.feature.coach.ui.header.CoachActivity
import com.fernandocorreia.khepri.feature.coach.ui.thread.Owed
import com.fernandocorreia.khepri.feature.coach.ui.thread.ThreadPhase
import com.fernandocorreia.khepri.feature.coach.ui.thread.ThreadUiState

/**
 * The quick coach (iOS `QuickCoachSession`): the orb on Today and one visit to the overlay it opens. [thread] is the
 * chat the visit made, once its first message went; [submitting] while that chat is being made; [notice] is why a
 * message could not go, and its words stay in [draft].
 */
data class QuickCoachUiState(
    val orb: Orb = Orb.Hidden,
    val open: Boolean = false,
    val draft: String = "",
    val conversationId: String? = null,
    val thread: ThreadUiState? = null,
    val submitting: Boolean = false,
    val notice: AppError? = null,
) {
    /** Nothing said yet and nothing on its way: the card says what to ask about. */
    val asksForWords: Boolean
        get() = thread?.messages.isNullOrEmpty() && !replying && !(submitting || notice != null)

    val canSend: Boolean
        get() =
            draft.isNotBlank() &&
                !submitting &&
                (thread == null || thread.phase is ThreadPhase.Failed || thread.canSend)

    val replying: Boolean
        get() = thread?.phase == ThreadPhase.Replying

    /**
     * The chat can open in full. Not while an approval is being answered: the server reports it unanswered until its
     * tools are done, so the full thread would offer the same Allow and Not Now again.
     */
    val canOpenChat: Boolean
        get() = thread?.deciding != true && thread?.owed != Owed.Decision

    val activity: CoachActivity
        get() =
            when {
                thread != null -> CoachActivity.resolve(thread, done = false)
                submitting -> CoachActivity.CatchingUp
                else -> CoachActivity.Ready
            }
}

enum class Orb {
    /** AI is off, or the guided tour has the screen. */
    Hidden,
    Shown,

    /** Never held on this device: "Hold to ask" beside it. */
    WithHint,
}

sealed interface QuickCoachEvent {
    /** The orb was held. */
    data object Open : QuickCoachEvent

    data class DraftChanged(val text: String) : QuickCoachEvent

    data object Send : QuickCoachEvent

    data object Stop : QuickCoachEvent

    data class Decide(val approve: Boolean) : QuickCoachEvent

    data class Rate(val messageId: String, val helpful: Boolean) : QuickCoachEvent

    /** What the tabs show, sheets aside. */
    data class Moved(val place: Route) : QuickCoachEvent

    data object Foreground : QuickCoachEvent

    data object Background : QuickCoachEvent

    data object Close : QuickCoachEvent
}
