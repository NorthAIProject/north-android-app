package com.fernandocorreia.khepri.feature.coach.ui.list

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationSummary
import com.fernandocorreia.khepri.feature.coach.ui.components.Staleness
import java.time.Instant

/**
 * The Coach tab. [aiOff] (the account declined AI data sharing) stands in for everything else; [now] is what "5 minutes
 * ago" counts from; [undoable] is a row just deleted, which Undo brings back; [starting] while a new conversation is on
 * its way; [problem] is one that could not be started or deleted, until it is dismissed.
 */
data class CoachUiState(
    val aiOff: Boolean = false,
    val conversations: Loadable<List<ConversationSummary>> = Loadable.Loading,
    val stale: Staleness? = null,
    val now: Instant = Instant.EPOCH,
    val undoable: String? = null,
    val starting: Boolean = false,
    val problem: AppError? = null,
)

sealed interface CoachEvent {
    /** The screen started: back in the foreground, on the tab, or from a thread. */
    data object Reload : CoachEvent

    /** Pull to refresh, or Try Again. */
    data object Refresh : CoachEvent

    /** A row tapped. */
    data class Open(val id: String) : CoachEvent

    data class New(val reflection: Boolean) : CoachEvent

    /** "Ask the coach" elsewhere: a new conversation with [draft] in the composer, unsent. */
    data class Ask(val draft: String) : CoachEvent

    /** Takes the row away; the server is told on [CommitDelete]. */
    data class Delete(val id: String) : CoachEvent

    data class UndoDelete(val id: String) : CoachEvent

    /** The time to undo is over, or the screen is left. */
    data class CommitDelete(val id: String) : CoachEvent

    data object DismissProblem : CoachEvent
}

sealed interface CoachEffect {
    data class Open(val id: String, val draft: String?) : CoachEffect
}
