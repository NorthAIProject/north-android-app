package com.fernandocorreia.khepri.feature.nutrition.ui.plan

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PlanOverage
import com.fernandocorreia.khepri.core.ui.OverageDialog
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlanEdit
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanWrite
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.EditMealPlan
import com.fernandocorreia.khepri.feature.nutrition.ui.components.shown
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** How a change to a plan stands. [over] asks about one refused for putting days over their target. */
data class PlanEditState(
    val saving: Boolean = false,
    val over: PlanOverage? = null,
    val error: AppError? = null,
)

/**
 * Changes one plan, a change at a time, for its page and for each sheet over it. One the server refused for going over
 * a day's target is kept, to be sent again just as it was when the person says so.
 */
internal class PlanEditing(
    private val planId: String,
    private val edit: EditMealPlan,
    private val scope: CoroutineScope,
) {
    private class Change(val edit: MealPlanEdit, val onSaved: () -> Unit)

    private val mutable = MutableStateFlow(PlanEditState())
    val state: StateFlow<PlanEditState> = mutable.asStateFlow()
    private var refused: Change? = null

    fun send(change: MealPlanEdit, onSaved: () -> Unit = {}) = launchSave(Change(change, onSaved), confirmed = false)

    /** Sends what was refused once more, accepting the days over target. */
    fun saveAnyway() {
        refused?.let { launchSave(it, confirmed = true) }
    }

    /** Leaves out what was refused. */
    fun leaveOut() {
        refused = null
        mutable.update { it.copy(over = null) }
    }

    private fun launchSave(change: Change, confirmed: Boolean) {
        if (mutable.value.saving) return
        refused = null
        mutable.value = PlanEditState(saving = true)
        scope.launch {
            when (val answer = edit(planId, change.edit, confirmed)) {
                is Outcome.Err -> mutable.value = PlanEditState(error = answer.error.shown())
                is Outcome.Ok -> answered(change, answer.value)
            }
        }
    }

    private fun answered(change: Change, write: PlanWrite) {
        when (write) {
            PlanWrite.Saved -> {
                mutable.value = PlanEditState()
                change.onSaved()
            }
            is PlanWrite.Over -> {
                refused = change
                mutable.value = PlanEditState(over = write.overage)
            }
        }
    }
}

/** Asks over a page or a sheet about the change it sent that goes over a day's target. */
@Composable
internal fun OverageQuestion(edit: PlanEditState, onSaveAnyway: () -> Unit, onLeaveOut: () -> Unit) {
    edit.over?.let {
        OverageDialog(
            it,
            title = stringResource(R.string.that_would_go_over_your_target),
            tag = "meal-plan",
            onSaveAnyway = onSaveAnyway,
            onDismiss = onLeaveOut,
        )
    }
}
