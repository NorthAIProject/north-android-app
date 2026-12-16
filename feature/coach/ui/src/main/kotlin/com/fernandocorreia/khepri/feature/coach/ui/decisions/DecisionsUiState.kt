package com.fernandocorreia.khepri.feature.coach.ui.decisions

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.coach.domain.model.Decision
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionDraft
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionLog
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * iOS `DecisionsScreen`. [problem] is a failed refresh said above the list; [deleted] are hidden while Undo is offered;
 * [creating] is the New Decision form when it is open. [zone] is the app clock's, for the dates.
 */
data class DecisionsUiState(
    val log: Loadable<DecisionLog> = Loadable.Loading,
    val zone: ZoneId = ZoneOffset.UTC,
    val problem: AppError? = null,
    val deleted: Set<String> = emptySet(),
    val undoable: String? = null,
    val creating: DecisionForm? = null,
) {
    fun shown(log: DecisionLog): List<Decision> = log.decisions.filterNot { it.id in deleted }
}

/** A form on its way to the server, or back from it with the reason it was refused. */
data class DecisionForm(
    val draft: DecisionDraft = DecisionDraft(),
    val saving: Boolean = false,
    val error: AppError? = null,
) {
    val canSave: Boolean
        get() = draft.canSave && !saving
}

sealed interface DecisionsEvent {
    data object Reload : DecisionsEvent

    data object Refresh : DecisionsEvent

    data object Back : DecisionsEvent

    data class Open(val id: String) : DecisionsEvent

    /** Gone from the list at once; the server hears of it when Undo is no longer offered. */
    data class Delete(val id: String) : DecisionsEvent

    data class UndoDelete(val id: String) : DecisionsEvent

    data class CommitDelete(val id: String) : DecisionsEvent

    data object New : DecisionsEvent

    data class FormChanged(val draft: DecisionDraft) : DecisionsEvent

    data object Save : DecisionsEvent

    data object CloseForm : DecisionsEvent
}
