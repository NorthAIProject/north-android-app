package com.fernandocorreia.khepri.feature.nutrition.ui.newplan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.PlanMacros
import com.fernandocorreia.khepri.core.navigation.ui.HoldSheet
import com.fernandocorreia.khepri.core.ui.ChoiceRow
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.Segment
import com.fernandocorreia.khepri.core.ui.Segments
import com.fernandocorreia.khepri.core.ui.SheetHeader
import com.fernandocorreia.khepri.core.ui.StepperRow
import com.fernandocorreia.khepri.core.ui.SwitchRow
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.carbTypeName
import com.fernandocorreia.khepri.core.ui.weekdayName
import com.fernandocorreia.khepri.feature.nutrition.domain.model.CarbType
import com.fernandocorreia.khepri.feature.nutrition.domain.model.CarbTypes
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MONDAY_FIRST
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanMode
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanOptions
import com.fernandocorreia.khepri.feature.nutrition.ui.components.CarbShare
import com.fernandocorreia.khepri.feature.nutrition.ui.components.ErrorLine
import com.fernandocorreia.khepri.feature.nutrition.ui.components.SheetSave
import com.fernandocorreia.khepri.feature.nutrition.ui.components.Waiting
import com.fernandocorreia.khepri.feature.nutrition.ui.components.dayCountText
import com.fernandocorreia.khepri.feature.nutrition.ui.components.detail
import com.fernandocorreia.khepri.feature.nutrition.ui.components.line
import com.fernandocorreia.khepri.feature.nutrition.ui.components.title

@Composable
fun NewMealPlanScreen(viewModel: NewMealPlanViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HoldSheet(state.saving)
    NewMealPlanContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun NewMealPlanContent(
    state: NewMealPlanUiState,
    onEvent: (NewMealPlanEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = state.options
    Column(modifier.fillMaxSize().imePadding().testTag("new-meal-plan-sheet")) {
        SheetHeader(
            stringResource(R.string.new_meal_plan),
            onCancel = { onEvent(NewMealPlanEvent.Cancel) },
            canCancel = !state.saving,
            confirm = {
                SheetSave(
                    state.saving,
                    state.canCreate,
                    { onEvent(NewMealPlanEvent.Create) },
                    label = stringResource(R.string.create),
                )
            },
        )
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(KhepriTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
        ) {
            state.error?.let { error ->
                val retry = { onEvent(NewMealPlanEvent.Retry) }
                ErrorLine(error, "new-meal-plan-error", onRetry = retry.takeIf { options == null })
            }
            when {
                options == null -> if (state.error == null) Waiting()
                options.target == null -> NoTarget(onEvent)
                else -> Form(options, state, onEvent)
            }
        }
    }
}

@Composable
private fun NoTarget(onEvent: (NewMealPlanEvent) -> Unit) {
    GroupedSection(footer = stringResource(R.string.meal_plans_are_built_on_the_daily_target)) {
        NavigationRow(
            stringResource(R.string.work_out_your_macro_target),
            onClick = { onEvent(NewMealPlanEvent.SetGoal) },
            modifier = Modifier.testTag("new-meal-plan-goal"),
        )
    }
}

@Composable
private fun Form(options: PlanOptions, state: NewMealPlanUiState, onEvent: (NewMealPlanEvent) -> Unit) {
    val form = state.form
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg)) {
        options.target?.let { target ->
            GroupedSection(header = stringResource(R.string.your_daily_target)) {
                GroupedRow { Text(target.line(), style = MaterialTheme.typography.bodyMedium) }
            }
        }
        KhepriTextField(
            value = form.name,
            onValueChange = { onEvent(NewMealPlanEvent.Name(it)) },
            label = stringResource(R.string.name_e_g_training_weeks),
            enabled = !state.saving,
            keyboardOptions =
                KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            modifier = Modifier.testTag("meal-plan-name"),
        )
        ModeChoice(form.mode, onEvent)
        GroupedSection(Modifier.selectableGroup(), header = stringResource(R.string.carbs_2)) {
            state.carbTypes.forEach { type ->
                ChoiceRow(
                    carbTypeName(type.id),
                    selected = form.carbType == type.id,
                    onClick = { onEvent(NewMealPlanEvent.Carbs(type.id)) },
                    detail = type.detail(),
                    enabled = !state.saving,
                    modifier = Modifier.testTag("carbs-${type.id}"),
                )
            }
            if (form.carbType == CarbTypes.CUSTOM) {
                CarbShare(form.customPct, { onEvent(NewMealPlanEvent.CustomShare(it)) }, enabled = !state.saving)
            }
        }
        if (form.mode == PlanMode.Easy) {
            GroupedSection(footer = stringResource(R.string.days_start_on_monday)) {
                StepperRow(
                    dayCountText(form.dayCount),
                    form.dayCount,
                    1..options.maxDays,
                    onChange = { onEvent(NewMealPlanEvent.DayCount(it)) },
                    tag = "meal-plan-days",
                    enabled = !state.saving,
                )
            }
        } else {
            Weekdays(form.weekdays, enabled = !state.saving, onEvent)
        }
    }
}

@Composable
private fun ModeChoice(mode: PlanMode, onEvent: (NewMealPlanEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
        Segments(
            PlanMode.entries.map { Segment(it, it.title(), "meal-plan-${it.name.lowercase()}") },
            mode,
            onSelect = { onEvent(NewMealPlanEvent.Mode(it)) },
        )
        Text(
            stringResource(
                if (mode == PlanMode.Easy) R.string.pick_a_carb_level_and_a_number_of_days
                else R.string.choose_weekdays_and_a_custom_carb_share
            ),
            style = MaterialTheme.typography.bodySmall,
            color = KhepriTheme.colors.mutedForeground,
            modifier = Modifier.padding(horizontal = KhepriTheme.spacing.lg),
        )
    }
}

@Composable
private fun Weekdays(chosen: Set<Int>, enabled: Boolean, onEvent: (NewMealPlanEvent) -> Unit) {
    GroupedSection(header = stringResource(R.string.weekdays)) {
        MONDAY_FIRST.forEach { weekday ->
            SwitchRow(
                weekdayName(weekday, appLocale()),
                checked = weekday in chosen,
                onCheckedChange = { onEvent(NewMealPlanEvent.Weekday(weekday)) },
                enabled = enabled,
                modifier = Modifier.testTag("meal-plan-weekday-$weekday"),
            )
        }
    }
}

@Preview
@Composable
private fun NewMealPlanPreview() {
    KhepriTheme {
        NewMealPlanContent(NewMealPlanUiState(previewOptions, MealPlanForm("Training weeks")), onEvent = {})
    }
}

internal val previewOptions =
    PlanOptions(
        maxDays = 7,
        carbTypes =
            listOf(
                CarbType("no_carb", 0.0, 10.0, advancedOnly = false, aboutGrams = 13.0),
                CarbType("low_carb", 11.0, 25.0, advancedOnly = false, aboutGrams = 47.0),
                CarbType(CarbTypes.MID, 26.0, 45.0, advancedOnly = false, aboutGrams = 92.0),
                CarbType("high_carb", 46.0, 100.0, advancedOnly = false, aboutGrams = 190.0),
                CarbType(CarbTypes.CUSTOM, 0.0, 100.0, advancedOnly = true),
            ),
        target = PlanMacros(calories = 2200.0, proteinG = 130.0, carbG = 260.0, fatG = 70.0),
    )
