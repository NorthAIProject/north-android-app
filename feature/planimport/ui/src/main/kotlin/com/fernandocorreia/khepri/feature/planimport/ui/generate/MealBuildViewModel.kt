package com.fernandocorreia.khepri.feature.planimport.ui.generate

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PlanKind
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealIntake
import com.fernandocorreia.khepri.feature.planimport.domain.model.PlanDrafts
import com.fernandocorreia.khepri.feature.planimport.domain.usecase.BuildMealPlan
import com.fernandocorreia.khepri.feature.planimport.domain.usecase.LoadMealIntake
import com.fernandocorreia.khepri.feature.planimport.ui.sheet.ImportBusy
import com.fernandocorreia.khepri.feature.planimport.ui.sheet.ImportProblem
import com.fernandocorreia.khepri.feature.planimport.ui.sheet.PlanReview
import com.fernandocorreia.khepri.feature.planimport.ui.sheet.PlanReviewActions
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * iOS `MealImportSheet` from the coach: the answers a meal plan is built around, then the draft's review. The answers
 * survive process death; a draft does not, and the server keeps the answers it was built from.
 */
@HiltViewModel
class MealBuildViewModel
@Inject
constructor(
    private val load: LoadMealIntake,
    private val build: BuildMealPlan,
    reviewing: PlanReviewActions,
    private val navigator: Navigator,
    private val saved: SavedStateHandle,
    bus: DataChangeBus,
) : ViewModel() {
    private data class Own(
        val form: MealBuildForm = MealBuildForm(),
        val hasTarget: Boolean? = null,
        val open: BuildMenu? = null,
    )

    private val own = MutableStateFlow(Own(form = savedForm() ?: MealBuildForm()))
    private val review =
        PlanReview(viewModelScope, reviewing, expecting = PlanKind.Meal) { navigator.close(Sheet.BuildMealPlan) }
    private var loading: Job? = null

    val state: StateFlow<MealBuildUiState> =
        combine(own, review.state) { own, review -> MealBuildUiState(own.form, own.hasTarget, own.open, review) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), MealBuildUiState(own.value.form))

    init {
        launchLoad()
        // A target may have just been worked out in Body & Goal, over this sheet.
        viewModelScope.launch {
            bus.reloads(DataScope.Nutrition).collect { if (own.value.hasTarget == false) launchLoad() }
        }
    }

    fun onEvent(event: MealBuildEvent) {
        if (event is MealBuildEvent.Review) return review.onEvent(event.event)
        if (review.state.value.isHeld) return
        when (event) {
            is MealBuildEvent.Open -> own.update { it.copy(open = event.menu) }
            MealBuildEvent.CloseMenu -> own.update { it.copy(open = null) }
            MealBuildEvent.SetGoal -> navigator.push(Route.BodyAndGoal)
            MealBuildEvent.Retry -> launchLoad()
            MealBuildEvent.Build -> if (own.value.hasTarget == true) launchBuild(own.value.form.toIntake())
            else -> edit(event)
        }
    }

    private fun edit(event: MealBuildEvent) {
        val form = own.value.form
        val edited =
            when (event) {
                is MealBuildEvent.Objective -> form.copy(objective = event.key)
                is MealBuildEvent.Days -> form.copy(days = event.count)
                is MealBuildEvent.Meals -> form.copy(mealsPerDay = event.count)
                is MealBuildEvent.Carbs -> form.copy(carbType = event.type)
                is MealBuildEvent.Exclusions -> form.copy(exclusions = event.text)
                is MealBuildEvent.Notes -> form.copy(notes = event.text)
                else -> form
            }
        saved[OBJECTIVE] = edited.objective
        saved[DAYS] = edited.days
        saved[MEALS] = edited.mealsPerDay
        saved[CARBS] = edited.carbType
        saved[EXCLUSIONS] = edited.exclusions
        saved[NOTES] = edited.notes
        own.update { it.copy(form = edited, open = null) }
    }

    private fun savedForm(): MealBuildForm? {
        val objective = saved.get<String>(OBJECTIVE) ?: return null
        val usual = MealBuildForm()
        return MealBuildForm(
            objective,
            saved[DAYS] ?: usual.days,
            saved[MEALS] ?: usual.mealsPerDay,
            saved[CARBS] ?: usual.carbType,
            saved[EXCLUSIONS] ?: usual.exclusions,
            saved[NOTES] ?: usual.notes,
        )
    }

    private fun launchLoad() {
        loading?.cancel()
        review.fail(null)
        loading = viewModelScope.launch {
            when (val answer = load()) {
                is Outcome.Ok -> {
                    val last = answer.value.last?.let(::MealBuildForm)
                    // Never over what was typed, before the answer or before process death.
                    val form = own.value.form.takeIf { OBJECTIVE in saved } ?: last ?: own.value.form
                    own.update { it.copy(form = form, hasTarget = answer.value.hasTarget) }
                }
                is Outcome.Err -> {
                    // The form still works without last time's answers; the server says if there is no target.
                    own.update { it.copy(hasTarget = it.hasTarget ?: true) }
                    review.fail(ImportProblem.Failed(answer.error))
                }
            }
        }
    }

    private fun launchBuild(intake: MealIntake) {
        review.busy(ImportBusy.Building)
        viewModelScope.launch {
            when (val answer = build(intake)) {
                is Outcome.Ok -> review.open(PlanDrafts(meal = answer.value))
                is Outcome.Err -> {
                    review.busy(null)
                    review.fail(ImportProblem.Failed(answer.error))
                }
            }
        }
    }

    private companion object {
        const val OBJECTIVE = "objective"
        const val DAYS = "days"
        const val MEALS = "meals"
        const val CARBS = "carbs"
        const val EXCLUSIONS = "exclusions"
        const val NOTES = "notes"
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
