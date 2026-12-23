package com.fernandocorreia.khepri.feature.planimport.ui.sheet

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PlanKind
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.planimport.domain.model.FoundPlan
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealSave
import com.fernandocorreia.khepri.feature.planimport.domain.model.PlanDrafts
import com.fernandocorreia.khepri.feature.planimport.domain.model.edited
import com.fernandocorreia.khepri.feature.planimport.domain.usecase.PreviewMealPlan
import com.fernandocorreia.khepri.feature.planimport.domain.usecase.SaveMealPlan
import com.fernandocorreia.khepri.feature.planimport.domain.usecase.SaveWorkoutPlan
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What a review asks of the server. */
class PlanReviewActions
@Inject
constructor(
    internal val saveWorkout: SaveWorkoutPlan,
    internal val previewMeal: PreviewMealPlan,
    internal val saveMeal: SaveMealPlan,
)

/**
 * The review of plans that are not saved yet, wherever they came from: each in turn, its edits, its totals and its
 * save. The sheet it is on [expecting] a kind says so of another. [onDone] once none is left, or they are given up.
 */
internal class PlanReview(
    private val scope: CoroutineScope,
    private val actions: PlanReviewActions,
    private val expecting: PlanKind,
    private val onDone: () -> Unit,
) {
    private val mutable = MutableStateFlow(PlanImportUiState())
    val state: StateFlow<PlanImportUiState> = mutable.asStateFlow()

    /** Still to be reviewed, the one on screen first. */
    private var waiting: List<FoundPlan> = emptyList()
    private var unread: String? = null
    private val totals =
        MealTotals(
            scope,
            actions.previewMeal,
            draft = { (mutable.value.page as? ImportPage.Meal)?.draft },
            onTotals = { draft, reason ->
                onPage<ImportPage.Meal> { ImportPage.Meal(draft) }
                mutable.update { it.copy(problem = reason) }
            },
            onFailed = ::fail,
        )

    fun open(drafts: PlanDrafts) {
        unread = drafts.unread
        waiting = drafts.plans(expecting)
        review()
    }

    /** What the sheet waits for before there is anything to review. */
    fun busy(busy: ImportBusy?) = mutable.update { it.copy(busy = busy) }

    fun fail(problem: ImportProblem?) {
        // The account signed out under it: the screen is going away.
        if ((problem as? ImportProblem.Failed)?.error == AppError.SignedOut) return
        mutable.update { it.copy(problem = problem) }
    }

    fun onEvent(event: PlanReviewEvent) {
        when (event) {
            is PlanReviewEvent.EditWorkout ->
                onPage<ImportPage.Workout> { ImportPage.Workout(it.draft.edited(event.edit)) }
            is PlanReviewEvent.EditMeal -> {
                onPage<ImportPage.Meal> { ImportPage.Meal(it.draft.edited(event.edit)) }
                totals.edited(event.edit)
            }
            PlanReviewEvent.NumberLeft -> totals.numberLeft()
            PlanReviewEvent.Save -> save(confirmOverage = false)
            PlanReviewEvent.SaveAnyway -> save(confirmOverage = true)
            PlanReviewEvent.CloseOverage -> mutable.update { it.copy(overage = null) }
            PlanReviewEvent.Close -> if (mutable.value.busy == null) next()
            PlanReviewEvent.Back -> back()
            PlanReviewEvent.KeepChecking -> mutable.update { it.copy(confirmsDiscard = false) }
            PlanReviewEvent.Discard -> onDone()
        }
    }

    /** Shows the first plan waiting, or is done when there is none left. */
    private fun review() {
        totals.cancel()
        val plan = waiting.firstOrNull() ?: return onDone()
        val found =
            when {
                waiting.size > 1 -> ImportNote.TwoPlans
                plan.kind != expecting -> ImportNote.OtherKind(plan.kind)
                else -> null
            }
        mutable.value =
            PlanImportUiState(
                page =
                    when (plan) {
                        is FoundPlan.Workout -> ImportPage.Workout(plan.draft)
                        is FoundPlan.Meal -> ImportPage.Meal(plan.draft)
                    },
                notes = listOfNotNull(found, unread?.let(ImportNote::Unread)),
                isLast = waiting.size == 1,
            )
    }

    /** The plan in hand was saved or passed over: on to the next, if any. */
    private fun next() {
        waiting = waiting.drop(1)
        review()
    }

    private fun back() {
        val now = mutable.value
        when {
            now.busy != null -> Unit
            now.page == ImportPage.Start -> onDone()
            else -> mutable.update { it.copy(confirmsDiscard = true) }
        }
    }

    private inline fun <reified T : ImportPage> onPage(change: (T) -> ImportPage) {
        mutable.update { now -> (now.page as? T)?.let { now.copy(page = change(it)) } ?: now }
    }

    private fun save(confirmOverage: Boolean) {
        val now = mutable.value
        if (!now.canSave) return
        totals.cancel()
        mutable.update { it.copy(busy = ImportBusy.Saving, overage = null) }
        scope.launch {
            when (val page = now.page) {
                ImportPage.Start -> Unit
                is ImportPage.Workout -> {
                    val outcome = actions.saveWorkout(page.draft)
                    busy(null)
                    if (outcome is Outcome.Err) fail(ImportProblem.Failed(outcome.error)) else next()
                }
                is ImportPage.Meal -> {
                    val outcome = actions.saveMeal(page.draft, confirmOverage)
                    busy(null)
                    mealSaved(outcome)
                }
            }
        }
    }

    private fun mealSaved(outcome: Outcome<MealSave>) {
        when (outcome) {
            is Outcome.Err -> {
                val problem = ImportProblem.Failed(outcome.error)
                fail(problem)
                if (outcome.error != AppError.SignedOut) totals.ask(reason = problem)
            }
            is Outcome.Ok ->
                when (val save = outcome.value) {
                    MealSave.Saved -> next()
                    is MealSave.Over -> {
                        mutable.update { it.copy(overage = save.overage) }
                        totals.ask()
                    }
                    is MealSave.Refused -> {
                        onPage<ImportPage.Meal> { ImportPage.Meal(save.draft.keepingIds(it.draft)) }
                        fail(ImportProblem.Failed(save.error))
                    }
                }
        }
    }
}
