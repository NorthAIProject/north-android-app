package com.fernandocorreia.khepri.feature.planimport.ui.sheet

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealDraft
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealEdit
import com.fernandocorreia.khepri.feature.planimport.domain.usecase.PreviewMealPlan
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Keeps a meal draft's totals, grams and checks up to date with its edits: the server works them all out. [draft] is
 * the one on screen now.
 */
internal class MealTotals(
    private val scope: CoroutineScope,
    private val preview: PreviewMealPlan,
    private val draft: () -> MealDraft?,
    private val onTotals: (MealDraft, reason: ImportProblem?) -> Unit,
    private val onFailed: (ImportProblem) -> Unit,
) {
    private var asking: Job? = null

    /** A number was cleared: the server would fill it in again, so it is asked only once the field is left. */
    private var blankNumber = false

    fun edited(edit: MealEdit) {
        val typed = edit is MealEdit.Grams || edit is MealEdit.CarbShare
        val blank = edit is MealEdit.Grams && edit.grams == null || edit is MealEdit.CarbShare && edit.percent == null
        when {
            !edit.movesTotals -> Unit
            blank -> {
                cancel()
                blankNumber = true
            }
            else -> ask(after = if (typed) TYPING_MS else 0)
        }
    }

    fun numberLeft() {
        if (blankNumber) ask()
    }

    fun cancel() {
        asking?.cancel()
        blankNumber = false
    }

    /**
     * Asks for the totals of what is on screen, replacing a request still in flight: its answer would describe a draft
     * that no longer exists. [reason], why a save was refused, stays on screen whatever comes back.
     */
    fun ask(after: Long = 0, reason: ImportProblem? = null) {
        cancel()
        asking = scope.launch {
            delay(after)
            var settled = false
            while (!settled) settled = askOnce(reason)
        }
    }

    /** False when something was typed meanwhile: the answer neither overwrites it nor leaves it uncounted. */
    private suspend fun askOnce(reason: ImportProblem?): Boolean {
        val sent = draft() ?: return true
        val answer = preview(sent)
        val settled = answer is Outcome.Err || draft() == sent
        when {
            answer is Outcome.Err -> onFailed(reason ?: ImportProblem.Failed(answer.error))
            answer is Outcome.Ok && settled -> onTotals(answer.value.keepingIds(sent), reason)
        }
        return settled
    }

    private companion object {
        /** Long enough that "150" is asked about once, not as 1, 15 and 150. */
        const val TYPING_MS = 500L
    }
}
