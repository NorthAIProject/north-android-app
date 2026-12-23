package com.fernandocorreia.khepri.feature.nutrition.ui.plan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.PlanMacros
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.PageFrame
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.core.ui.PlanAdvice
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionTopBar
import com.fernandocorreia.khepri.core.ui.StalenessLine
import com.fernandocorreia.khepri.feature.nutrition.domain.model.CarbTypes
import com.fernandocorreia.khepri.feature.nutrition.domain.model.DayStatus
import com.fernandocorreia.khepri.feature.nutrition.domain.model.DayTarget
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealOption
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanDay
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanMeal
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanMode
import com.fernandocorreia.khepri.feature.nutrition.domain.model.Portion
import com.fernandocorreia.khepri.feature.nutrition.ui.components.ErrorLine

@Composable
fun MealPlanScreen(viewModel: MealPlanViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    MealPlanContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun MealPlanContent(state: MealPlanUiState, onEvent: (MealPlanEvent) -> Unit, modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier.testTag("meal-plan"),
        containerColor = KhepriTheme.colors.background,
        contentColor = KhepriTheme.colors.foreground,
        topBar = { SectionTopBar(state.name, onBack = { onEvent(MealPlanEvent.Back) }) },
    ) { padding ->
        PageFrame(
            state.page,
            onRefresh = { onEvent(MealPlanEvent.Refresh) },
            tag = "meal-plan",
            modifier = Modifier.padding(padding),
        ) { plan ->
            Column(Modifier.fillMaxSize()) {
                // Over the list, not in it: the row that was changed may be days down.
                state.edit.error?.let {
                    ErrorLine(
                        it,
                        "meal-plan-error",
                        Modifier.padding(horizontal = KhepriTheme.spacing.lg, vertical = KhepriTheme.spacing.sm),
                    )
                }
                Plan(plan, state, onEvent)
            }
        }
    }
    state.asking?.let { PlanQuestionDialog(it, onEvent) }
    OverageQuestion(
        state.edit,
        onSaveAnyway = { onEvent(MealPlanEvent.SaveAnyway) },
        onLeaveOut = { onEvent(MealPlanEvent.LeaveOut) },
    )
}

@Composable
private fun Plan(plan: MealPlan, state: MealPlanUiState, onEvent: (MealPlanEvent) -> Unit) {
    val spacing = KhepriTheme.spacing
    val enabled = !state.edit.saving
    LazyColumn(
        Modifier.fillMaxSize().testTag("meal-plan-scroll"),
        contentPadding = PaddingValues(start = spacing.lg, top = spacing.sm, end = spacing.lg, bottom = spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(spacing.lg),
    ) {
        state.page.stale?.let { stale -> item("stale") { StalenessLine(stale) } }
        item("summary") { PlanSummary(plan, enabled, onEvent) }
        plan.notes?.let { notes -> item("notes") { PlanAdvice(notes, "meal-plan-notes") } }
        plan.days.forEach { day ->
            item("day-${day.id}") { DayHeader(plan, day, enabled, onEvent) }
            day.meals.forEach { meal ->
                item("meal-${meal.id}") { MealCard(meal, canAdd = plan.hasTarget, enabled, onEvent) }
            }
            item("add-${day.id}") {
                GroupedSection {
                    NavigationRow(
                        stringResource(R.string.add_a_meal),
                        onClick = { onEvent(MealPlanEvent.Ask(PlanQuestion.NewMeal(day.id))) },
                        icon = painterResource(R.drawable.ic_add),
                        chevron = false,
                        enabled = enabled && plan.hasTarget,
                        modifier = Modifier.testTag("add-meal-${day.weekday}"),
                    )
                }
            }
        }
        if (plan.freeWeekdays.isNotEmpty()) item("add-day") { AddDay(plan, enabled, onEvent) }
    }
}

@Preview
@Composable
private fun MealPlanPreview() {
    KhepriTheme {
        MealPlanContent(MealPlanUiState("Training weeks", PageState(Loadable.Content(previewPlan))), onEvent = {})
    }
}

private val previewTarget = PlanMacros(calories = 2200.0, proteinG = 130.0, carbG = 92.0, fatG = 70.0)

internal val previewPlan =
    MealPlan(
        id = "weeks",
        name = "Training weeks",
        description = "",
        carbType = CarbTypes.CUSTOM,
        mode = PlanMode.Advanced,
        customCarbPct = 40.0,
        target = previewTarget,
        notes = "Drink water with every meal.",
        days =
            listOf(
                PlanDay(
                    id = "mon",
                    weekday = 1,
                    own = DayTarget(DayTarget.Carbs.Band("low_carb"), proteinG = 150.0),
                    status =
                        DayStatus(
                            target = previewTarget,
                            consumed = PlanMacros(calories = 1240.0, proteinG = 84.0, carbG = 108.0, fatG = 31.0),
                            remaining = PlanMacros(calories = 960.0, proteinG = 46.0, carbG = -16.0, fatG = 39.0),
                            over = PlanMacros(calories = 0.0, proteinG = 0.0, carbG = 16.0, fatG = 0.0),
                        ),
                    meals =
                        listOf(
                            PlanMeal(
                                "Lunch",
                                listOf(
                                    MealOption(
                                        "lunch",
                                        1,
                                        642.0,
                                        listOf(
                                            Portion(
                                                "rice",
                                                "White rice",
                                                grams = 150.0,
                                                calories = 195.0,
                                                source = "1 chávena de arroz",
                                                estimated = true,
                                            ),
                                            Portion("oil", "Olive oil", 10.0, calories = 88.0, optional = true),
                                        ),
                                        "Frango",
                                    ),
                                    MealOption(
                                        "fish",
                                        place = 2,
                                        calories = 610.0,
                                        portions = listOf(Portion("cod", "Cod", grams = 180.0, calories = 148.0)),
                                    ),
                                ),
                            ),
                            PlanMeal(
                                "Snack",
                                listOf(MealOption("snack", place = 1, calories = 180.0, portions = emptyList())),
                                optional = true,
                            ),
                        ),
                ),
                PlanDay("wed", weekday = 3, meals = emptyList()),
            ),
    )
