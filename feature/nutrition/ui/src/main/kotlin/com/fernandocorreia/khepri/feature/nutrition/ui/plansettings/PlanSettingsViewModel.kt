package com.fernandocorreia.khepri.feature.nutrition.ui.plansettings

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.nutrition.domain.model.CarbTypes
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.model.withSettings
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.EditMealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.LoadMealPlan
import com.fernandocorreia.khepri.feature.nutrition.ui.components.shown
import com.fernandocorreia.khepri.feature.nutrition.ui.plan.PlanEditState
import com.fernandocorreia.khepri.feature.nutrition.ui.plan.PlanEditing
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch

data class PlanSettingsUiState(
    val name: String = "",
    val carbType: String = CarbTypes.MID,
    val customPct: Int = CarbTypes.CUSTOM_USUAL,
    /** The carb types the plan's mode allows; empty until the plan is read, and nothing can be changed before. */
    val carbTypes: List<String> = emptyList(),
    /** Why the plan could not be read. */
    val unread: AppError? = null,
    val edit: PlanEditState = PlanEditState(),
) {
    val canSave: Boolean
        get() = carbTypes.isNotEmpty() && name.isNotBlank() && !edit.saving
}

sealed interface PlanSettingsEvent {
    data class Name(val text: String) : PlanSettingsEvent

    data class Carbs(val type: String) : PlanSettingsEvent

    data class CustomShare(val percent: Int) : PlanSettingsEvent

    data object Retry : PlanSettingsEvent

    data object Save : PlanSettingsEvent

    data object SaveAnyway : PlanSettingsEvent

    data object LeaveOut : PlanSettingsEvent

    data object Cancel : PlanSettingsEvent
}

/** iOS `PlanSettingsSheet`: a plan's name and carbs. What was changed survives process death. */
@HiltViewModel(assistedFactory = PlanSettingsViewModel.Factory::class)
class PlanSettingsViewModel
@AssistedInject
constructor(
    @Assisted private val route: Sheet.MealPlanSettings,
    private val load: LoadMealPlan,
    edit: EditMealPlan,
    private val navigator: Navigator,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val editing = PlanEditing(route.planId, edit, viewModelScope)
    private val form = MutableStateFlow(PlanSettingsUiState())
    val state: StateFlow<PlanSettingsUiState> =
        combine(form, editing.state) { form, edit -> form.copy(edit = edit) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), PlanSettingsUiState())

    init {
        launchLoad()
    }

    fun onEvent(event: PlanSettingsEvent) {
        if (editing.state.value.saving) return
        when (event) {
            is PlanSettingsEvent.Name -> change { copy(name = event.text) }
            is PlanSettingsEvent.Carbs -> change { copy(carbType = event.type) }
            is PlanSettingsEvent.CustomShare -> change { copy(customPct = event.percent) }
            PlanSettingsEvent.Retry -> launchLoad()
            PlanSettingsEvent.Save -> if (form.value.canSave) save(form.value)
            PlanSettingsEvent.SaveAnyway -> editing.saveAnyway()
            PlanSettingsEvent.LeaveOut -> editing.leaveOut()
            PlanSettingsEvent.Cancel -> navigator.close(route)
        }
    }

    private fun launchLoad() {
        form.value = PlanSettingsUiState()
        viewModelScope.launch {
            form.value =
                when (val plan = load(route.planId)) {
                    is Outcome.Ok -> filled(plan.value)
                    is Outcome.Err -> PlanSettingsUiState(unread = plan.error.shown())
                }
        }
    }

    /** The plan as it is, or what was changed over it before the process died. */
    private fun filled(plan: MealPlan) =
        PlanSettingsUiState(
            name = saved[NAME] ?: plan.name,
            carbType = saved[CARBS] ?: plan.carbType,
            customPct = saved[SHARE] ?: plan.customCarbPct?.roundToInt() ?: CarbTypes.CUSTOM_USUAL,
            carbTypes = if (plan.isAdvanced) CarbTypes.PRESETS + CarbTypes.CUSTOM else CarbTypes.PRESETS,
        )

    private fun change(change: PlanSettingsUiState.() -> PlanSettingsUiState) {
        if (form.value.carbTypes.isEmpty()) return
        val changed = form.updateAndGet { it.change() }
        saved[NAME] = changed.name
        saved[CARBS] = changed.carbType
        saved[SHARE] = changed.customPct
    }

    private fun save(form: PlanSettingsUiState) {
        viewModelScope.launch {
            // The plan as it is now: its mode and description are sent back with it.
            val plan = (load(route.planId) as? Outcome.Ok)?.value ?: return@launch
            val change = plan.withSettings(form.name, form.carbType, form.customPct.toDouble())
            editing.send(change) { navigator.close(route) }
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(route: Sheet.MealPlanSettings): PlanSettingsViewModel
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val NAME = "name"
        const val CARBS = "carbs"
        const val SHARE = "share"
    }
}
