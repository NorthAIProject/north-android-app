package com.fernandocorreia.khepri.feature.progress.ui.goals.detail

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalDetail
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalMilestone
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalStatus
import java.time.Instant

/** What stands open over the page, one at a time. */
enum class GoalOverlay {
    Options,
    Status,
    Delete,
}

/** Where on the page a change was refused. */
enum class GoalPart {
    Goal,
    Milestones,
}

data class GoalRefusal(val part: GoalPart, val error: AppError)

/** [milestone] is the one being typed. [pending] names what is being changed, by milestone id or a key of its own. */
data class GoalUiState(
    val page: PageState<GoalDetail> = PageState(),
    val milestone: String = "",
    val pending: Set<String> = emptySet(),
    val refusal: GoalRefusal? = null,
    val overlay: GoalOverlay? = null,
    val now: Instant = Instant.EPOCH,
) {
    val canAdd: Boolean
        get() = milestone.isNotBlank() && NEW_MILESTONE !in pending

    companion object {
        const val NEW_MILESTONE = "new-milestone"
        const val GOAL = "goal"
    }
}

sealed interface GoalEvent {
    data class Show(val overlay: GoalOverlay?) : GoalEvent

    data class PickStatus(val status: GoalStatus) : GoalEvent

    data class Mark(val id: String, val done: Boolean) : GoalEvent

    data class Type(val milestone: String) : GoalEvent

    data object AddMilestone : GoalEvent

    data class EditMilestone(val milestone: GoalMilestone) : GoalEvent

    data class DeleteMilestone(val id: String) : GoalEvent

    data object AddNote : GoalEvent

    data object Edit : GoalEvent

    data object Delete : GoalEvent

    data object Refresh : GoalEvent

    data object Back : GoalEvent
}
