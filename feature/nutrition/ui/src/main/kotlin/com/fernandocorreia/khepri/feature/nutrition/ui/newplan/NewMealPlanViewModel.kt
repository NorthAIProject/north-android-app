package com.fernandocorreia.khepri.feature.nutrition.ui.newplan

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.nutrition.domain.model.NewMealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanMode
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanOptions
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.CreateMealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.LoadPlanOptions
import com.fernandocorreia.khepri.feature.nutrition.ui.components.shown
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** iOS `NewPlanSheet`. The form comes back after process death; its options are read again. */
@HiltViewModel
class NewMealPlanViewModel
@Inject
constructor(
    private val load: LoadPlanOptions,
    private val create: CreateMealPlan,
    private val navigator: Navigator,
    private val saved: SavedStateHandle,
    bus: DataChangeBus,
) : ViewModel() {
    private val mutable = MutableStateFlow(NewMealPlanUiState(form = savedForm()))
    val state: StateFlow<NewMealPlanUiState> = mutable.asStateFlow()
    private var loading: Job? = null

    init {
        launchOptions()
        // A target may have just been worked out in Body & Goal, over this sheet.
        viewModelScope.launch {
            bus.reloads(DataScope.Nutrition).collect { if (!mutable.value.saving) launchOptions() }
        }
    }

    fun onEvent(event: NewMealPlanEvent) {
        if (mutable.value.saving) return
        when (event) {
            is NewMealPlanEvent.Name -> edit { copy(name = event.text) }
            is NewMealPlanEvent.Mode -> edit { withMode(event.mode) }
            is NewMealPlanEvent.Carbs -> edit { copy(carbType = event.type) }
            is NewMealPlanEvent.CustomShare -> edit { copy(customPct = event.percent) }
            is NewMealPlanEvent.DayCount -> edit { copy(dayCount = event.days) }
            is NewMealPlanEvent.Weekday -> edit { toggle(event.fromSunday) }
            NewMealPlanEvent.SetGoal -> navigator.push(Route.BodyAndGoal)
            NewMealPlanEvent.Retry -> launchOptions()
            NewMealPlanEvent.Create -> if (mutable.value.canCreate) save(mutable.value.form.toPlan())
            NewMealPlanEvent.Cancel -> navigator.close(Sheet.NewMealPlan)
        }
    }

    private fun edit(change: MealPlanForm.() -> MealPlanForm) {
        val form = mutable.value.form.change()
        saved[NAME] = form.name
        saved[ADVANCED] = form.mode == PlanMode.Advanced
        saved[CARBS] = form.carbType
        saved[SHARE] = form.customPct
        saved[DAYS] = form.dayCount
        saved[WEEKDAYS] = form.weekdays.toIntArray()
        mutable.update { it.copy(form = form) }
    }

    private fun savedForm(): MealPlanForm {
        val usual = MealPlanForm()
        return MealPlanForm(
            name = saved[NAME] ?: usual.name,
            mode = if (saved.get<Boolean>(ADVANCED) == true) PlanMode.Advanced else PlanMode.Easy,
            carbType = saved[CARBS] ?: usual.carbType,
            customPct = saved[SHARE] ?: usual.customPct,
            dayCount = saved[DAYS] ?: usual.dayCount,
            weekdays = saved.get<IntArray>(WEEKDAYS)?.toSet() ?: usual.weekdays,
        )
    }

    private fun launchOptions() {
        loading?.cancel()
        loading = viewModelScope.launch {
            mutable.update { it.copy(error = null) }
            val answer = load()
            mutable.update {
                when (answer) {
                    is Outcome.Ok -> it.copy(options = answer.value, form = it.form.within(answer.value))
                    is Outcome.Err -> it.copy(error = answer.error.shown())
                }
            }
        }
    }

    private fun MealPlanForm.within(options: PlanOptions) =
        copy(dayCount = dayCount.coerceIn(1, options.maxDays.coerceAtLeast(1)))

    private fun save(plan: NewMealPlan) {
        mutable.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            when (val outcome = create(plan)) {
                is Outcome.Ok -> navigator.close(Sheet.NewMealPlan)
                is Outcome.Err -> mutable.update { it.copy(saving = false, error = outcome.error.shown()) }
            }
        }
    }

    private companion object {
        const val NAME = "name"
        const val ADVANCED = "advanced"
        const val CARBS = "carbs"
        const val SHARE = "share"
        const val DAYS = "days"
        const val WEEKDAYS = "weekdays"
    }
}
