package com.fernandocorreia.khepri.feature.planimport.ui.generate

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.ui.HoldSheet
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.MenuRow
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.StepperRow
import com.fernandocorreia.khepri.core.ui.carbTypeName
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealDraft
import com.fernandocorreia.khepri.feature.planimport.ui.sheet.ImportDialogs
import com.fernandocorreia.khepri.feature.planimport.ui.sheet.PlanReviewContent
import com.fernandocorreia.khepri.feature.planimport.ui.sheet.PlanReviewEvent

/** Build with AI: the answers, then the review an imported meal plan gets. */
@Composable
fun MealBuildScreen(viewModel: MealBuildViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val focus = LocalFocusManager.current
    val review = state.review
    HoldSheet(review.isHeld, onBack = { viewModel.onEvent(MealBuildEvent.Review(PlanReviewEvent.Back)) })
    LaunchedEffect(review.busy) { if (review.busy != null) focus.clearFocus() }
    MealBuildContent(state, viewModel::onEvent, modifier)
    ImportDialogs(review, onEvent = { viewModel.onEvent(MealBuildEvent.Review(it)) })
}

@Composable
internal fun MealBuildContent(
    state: MealBuildUiState,
    onEvent: (MealBuildEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    PlanReviewContent(
        state.review,
        onEvent = { onEvent(MealBuildEvent.Review(it)) },
        title = stringResource(R.string.build_meal_plan),
        tag = "meal-build-sheet",
        modifier = modifier,
    ) {
        when (state.hasTarget) {
            null -> Loading()
            false -> NoTarget(onEvent)
            true -> Answers(state, onEvent)
        }
    }
}

@Composable
private fun Loading() {
    Box(Modifier.fillMaxWidth().padding(KhepriTheme.spacing.xxl), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = KhepriTheme.colors.signal)
    }
}

@Composable
private fun NoTarget(onEvent: (MealBuildEvent) -> Unit) {
    GroupedSection(footer = stringResource(R.string.meal_plans_are_built_on_the_daily_target)) {
        NavigationRow(
            stringResource(R.string.work_out_your_macro_target),
            onClick = { onEvent(MealBuildEvent.SetGoal) },
            modifier = Modifier.testTag("meal-build-goal"),
        )
    }
}

@Composable
private fun Answers(state: MealBuildUiState, onEvent: (MealBuildEvent) -> Unit) {
    val form = state.form
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg)) {
        GroupedSection(footer = stringResource(R.string.every_day_is_built_to_your_macro_target)) {
            val objectives =
                listOf(
                    stringResource(R.string.lose_fat),
                    stringResource(R.string.maintain),
                    stringResource(R.string.build_muscle),
                )
            Menu(
                R.string.goal,
                MealBuildForm.OBJECTIVES.zip(objectives),
                form.objective,
                BuildMenu.Objective,
                state,
                onEvent,
            ) {
                onEvent(MealBuildEvent.Objective(it))
            }
            Count(R.string.different_days, form.days, MealBuildForm.DAYS, "meal-build-days") {
                onEvent(MealBuildEvent.Days(it))
            }
            Count(R.string.meals_per_day, form.mealsPerDay, MealBuildForm.MEALS, "meal-build-meals") {
                onEvent(MealBuildEvent.Meals(it))
            }
            val carbs = MealDraft.CARB_TYPES.map { it to carbTypeName(it) }
            Menu(R.string.carbs_2, carbs, form.carbType, BuildMenu.Carbs, state, onEvent) {
                onEvent(MealBuildEvent.Carbs(it))
            }
        }
        Words(
            R.string.foods_to_leave_out,
            R.string.dairy_peanuts_mushrooms,
            form.exclusions,
            "meal-build-exclusions",
            footer = R.string.separate_them_with_commas_rumosol_also,
        ) {
            onEvent(MealBuildEvent.Exclusions(it))
        }
        Words(
            R.string.anything_else_2,
            R.string.cheap_quick_breakfasts_optional,
            form.notes,
            "meal-build-notes",
        ) {
            onEvent(MealBuildEvent.Notes(it))
        }
        Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
            ProminentButton(
                stringResource(R.string.build_my_plan),
                onClick = { onEvent(MealBuildEvent.Build) },
                modifier = Modifier.testTag("meal-build"),
            )
            Quiet(R.string.this_takes_up_to_a_minute_youll_review)
        }
    }
}

@Composable
private fun Menu(
    @StringRes label: Int,
    options: List<Pair<String, String>>,
    chosen: String,
    menu: BuildMenu,
    state: MealBuildUiState,
    onEvent: (MealBuildEvent) -> Unit,
    onPick: (String) -> Unit,
) {
    MenuRow(
        stringResource(label),
        value = options.firstOrNull { it.first == chosen }?.second.orEmpty(),
        options = options,
        chosen = chosen,
        open = state.open == menu,
        onOpen = { onEvent(MealBuildEvent.Open(menu)) },
        onDismiss = { onEvent(MealBuildEvent.CloseMenu) },
        onPick = onPick,
        tag = "meal-build-${menu.name.lowercase()}",
    )
}

@Composable
private fun Count(@StringRes label: Int, value: Int, range: IntRange, tag: String, onChange: (Int) -> Unit) {
    StepperRow(
        stringResource(R.string.x_x_2, stringResource(label), "$value"),
        value,
        range,
        onChange = onChange,
        tag = tag,
    )
}

/** A few words of the person's own, under what they are for. */
@Composable
private fun Words(
    @StringRes label: Int,
    @StringRes example: Int,
    text: String,
    tag: String,
    @StringRes footer: Int? = null,
    onChange: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
        KhepriTextField(
            value = text,
            onValueChange = onChange,
            label = stringResource(label),
            placeholder = stringResource(example),
            singleLine = false,
            maxLines = 4,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.testTag(tag),
        )
        footer?.let { Quiet(it) }
    }
}

@Composable
private fun Quiet(@StringRes text: Int) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.bodySmall,
        color = KhepriTheme.colors.mutedForeground,
        modifier = Modifier.padding(horizontal = KhepriTheme.spacing.lg),
    )
}

@Preview
@Composable
private fun MealBuildPreview() {
    KhepriTheme { MealBuildContent(MealBuildUiState(hasTarget = true), onEvent = {}) }
}
