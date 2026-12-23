package com.fernandocorreia.khepri.feature.nutrition.ui.daytarget

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.nutrition.domain.model.DayTarget
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlanEdit
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanDay
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.EditMealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.LoadMealPlan
import com.fernandocorreia.khepri.feature.nutrition.ui.components.shown
import com.fernandocorreia.khepri.feature.nutrition.ui.plan.PlanEditing
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch

/** iOS `DayTargetSheet`: what one day of an advanced plan asks for itself. What was typed survives process death. */
@HiltViewModel(assistedFactory = DayTargetViewModel.Factory::class)
class DayTargetViewModel
@AssistedInject
constructor(
    @Assisted private val route: Sheet.MealDayTarget,
    private val load: LoadMealPlan,
    edit: EditMealPlan,
    private val navigator: Navigator,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val editing = PlanEditing(route.planId, edit, viewModelScope)
    private val form = MutableStateFlow(DayTargetUiState())
    val state: StateFlow<DayTargetUiState> =
        combine(form, editing.state) { form, edit -> form.copy(edit = edit) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DayTargetUiState())

    init {
        launchLoad()
    }

    fun onEvent(event: DayTargetEvent) {
        if (editing.state.value.saving) return
        when (event) {
            is DayTargetEvent.Rule -> change { copy(rule = event.rule) }
            is DayTargetEvent.Carbs -> change { copy(carbG = event.grams) }
            is DayTargetEvent.Protein -> change { copy(proteinG = event.grams) }
            is DayTargetEvent.Fat -> change { copy(fatG = event.grams) }
            DayTargetEvent.Retry -> launchLoad()
            DayTargetEvent.Save -> if (form.value.weekday != null) save()
            DayTargetEvent.SaveAnyway -> editing.saveAnyway()
            DayTargetEvent.LeaveOut -> editing.leaveOut()
            DayTargetEvent.Cancel -> navigator.close(route)
        }
    }

    private fun launchLoad() {
        form.value = DayTargetUiState()
        viewModelScope.launch {
            when (val plan = load(route.planId)) {
                is Outcome.Ok -> show(plan.value)
                is Outcome.Err -> form.value = DayTargetUiState(unread = plan.error.shown())
            }
        }
    }

    private fun show(plan: MealPlan) {
        when (val day = plan.day(route.dayId)) {
            null -> navigator.close(route)
            else -> form.value = filled(day).copy(limits = plan.target)
        }
    }

    private fun change(change: DayTargetUiState.() -> DayTargetUiState) {
        if (form.value.weekday == null) return
        val changed = form.updateAndGet { it.change() }
        saved[RULE] = changed.rule.key
        saved[CARBS] = changed.carbG
        saved[PROTEIN] = changed.proteinG
        saved[FAT] = changed.fatG
    }

    private fun save() =
        editing.send(MealPlanEdit.ChangeDay(route.dayId, form.value.toTarget())) { navigator.close(route) }

    /** The day as it is, or what was typed over it before the process died. */
    private fun filled(day: PlanDay): DayTargetUiState {
        val rule = saved.get<String>(RULE)
        val own = day.own.carbs
        return if (rule != null) {
            DayTargetUiState(
                day.weekday,
                rule = CarbRule.of(rule),
                carbG = saved[CARBS],
                proteinG = saved[PROTEIN],
                fatG = saved[FAT],
            )
        } else {
            DayTargetUiState(
                day.weekday,
                rule =
                    when (own) {
                        DayTarget.Carbs.Plan -> CarbRule.Plan
                        is DayTarget.Carbs.Band -> CarbRule.Band(own.type)
                        is DayTarget.Carbs.Grams -> CarbRule.Exact
                    },
                carbG = (own as? DayTarget.Carbs.Grams)?.grams,
                proteinG = day.own.proteinG,
                fatG = day.own.fatG,
            )
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(route: Sheet.MealDayTarget): DayTargetViewModel
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val RULE = "rule"
        const val CARBS = "carbs"
        const val PROTEIN = "protein"
        const val FAT = "fat"
    }
}
