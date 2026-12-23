package com.fernandocorreia.khepri.feature.checkins.ui.inbox

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.checkins.domain.model.GoalOption
import com.fernandocorreia.khepri.feature.checkins.domain.model.Inbox
import com.fernandocorreia.khepri.feature.checkins.domain.model.InboxFiling

data class InboxUiState(
    val page: PageState<Inbox> = PageState(),
    /** The active goals an item can become a note on. */
    val goals: List<GoalOption> = emptyList(),
    val text: String = "",
    val saving: Boolean = false,
    /** The items being filed or dismissed. */
    val leaving: Set<String> = emptySet(),
    /** The item asked about in "Which goal?". */
    val choosingGoalFor: String? = null,
    /** Why the last thing asked for did not happen. */
    val error: AppError? = null,
) {
    val open: Int
        get() = (page.content as? Loadable.Content)?.value?.open ?: 0

    val canSave: Boolean
        get() = !saving && text.isNotBlank()
}

sealed interface InboxEvent {
    data class Text(val text: String) : InboxEvent

    /** Saves what was typed. Ignored while it is being saved. */
    data object Save : InboxEvent

    data class File(val id: String, val filing: InboxFiling) : InboxEvent

    /** Asks "Which goal?". */
    data class AskGoal(val id: String) : InboxEvent

    data object CloseGoals : InboxEvent

    data class Dismiss(val id: String) : InboxEvent

    data object Refresh : InboxEvent

    data object Back : InboxEvent
}
