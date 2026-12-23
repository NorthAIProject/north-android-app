package com.fernandocorreia.khepri.feature.planimport.ui.sheet

import androidx.compose.runtime.Immutable
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.PlanKind
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealDraft
import com.fernandocorreia.khepri.feature.planimport.domain.model.PlanOverage
import com.fernandocorreia.khepri.feature.planimport.domain.model.WorkoutDraft

/** The import sheet: the start, then each plan the file held under review, one at a time. */
@Immutable
data class PlanImportUiState(
    val page: ImportPage = ImportPage.Start,
    val notes: List<ImportNote> = emptyList(),
    /** No other plan from the same file waits behind this one. */
    val isLast: Boolean = true,
    val busy: ImportBusy? = null,
    val problem: ImportProblem? = null,
    val overage: PlanOverage? = null,
    /** Back was pressed on a draft; the person is asked before it is lost. */
    val confirmsDiscard: Boolean = false,
) {
    /** A swipe or a tap outside would lose what is on screen, or the answer on its way. */
    val isHeld: Boolean
        get() = busy != null || page != ImportPage.Start

    val canSave: Boolean
        get() =
            busy == null &&
                when (page) {
                    ImportPage.Start -> false
                    is ImportPage.Workout -> page.draft.isReadyToSave
                    is ImportPage.Meal -> page.draft.hasTarget
                }
}

@Immutable
sealed interface ImportPage {
    data object Start : ImportPage

    data class Workout(val draft: WorkoutDraft) : ImportPage

    data class Meal(val draft: MealDraft) : ImportPage
}

enum class ImportBusy {
    Reading,
    Saving,
}

/** What is said above a draft. */
sealed interface ImportNote {
    data object TwoPlans : ImportNote

    /** The plan is not of the kind the screen was about; it will be found under [kind]. */
    data class OtherKind(val kind: PlanKind) : ImportNote

    /** The server's reason the file's other plan could not be read. */
    data class Unread(val reason: String) : ImportNote
}

sealed interface ImportProblem {
    data object UnreadableFile : ImportProblem

    data object UnreadablePhoto : ImportProblem

    data object TooLarge : ImportProblem

    data object NoCamera : ImportProblem

    data class Failed(val error: AppError) : ImportProblem
}
