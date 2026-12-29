package com.fernandocorreia.khepri.feature.nutrition.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.PlanMacros
import com.fernandocorreia.khepri.core.ui.ActionRow
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.PageBody
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.RowAction
import com.fernandocorreia.khepri.core.ui.wholeNumber
import com.fernandocorreia.khepri.feature.nutrition.domain.model.EatenFood
import com.fernandocorreia.khepri.feature.nutrition.domain.model.FoodLog
import com.fernandocorreia.khepri.feature.nutrition.ui.R as NutritionR
import com.fernandocorreia.khepri.feature.nutrition.ui.components.LabeledValue
import com.fernandocorreia.khepri.feature.nutrition.ui.components.MacroGauge
import com.fernandocorreia.khepri.feature.nutrition.ui.components.gramsText
import com.fernandocorreia.khepri.feature.nutrition.ui.components.kcalText
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun FoodLogPart(viewModel: FoodLogViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    FoodLogContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun FoodLogContent(state: FoodLogUiState, onEvent: (FoodLogEvent) -> Unit, modifier: Modifier = Modifier) {
    PageBody(state.page, onRefresh = { onEvent(FoodLogEvent.Refresh) }, tag = "food-log", modifier = modifier) { log ->
        state.error?.let { ErrorLine(it, "food-log-error") }
        Totals(log, onSetGoal = { onEvent(FoodLogEvent.SetGoal) })
        GroupedSection(header = stringResource(R.string.eaten)) {
            if (log.eaten.isEmpty()) {
                GroupedRow(Modifier.testTag("nothing-eaten")) {
                    Text(
                        stringResource(R.string.nothing_logged_yet_today),
                        style = MaterialTheme.typography.bodyLarge,
                        color = KhepriTheme.colors.mutedForeground,
                    )
                }
            }
            log.eaten.forEach { food ->
                key(food.id) { Eaten(food, food.id !in state.deleting) { onEvent(FoodLogEvent.Delete(food.id)) } }
            }
            NavigationRow(
                stringResource(R.string.log_food),
                onClick = { onEvent(FoodLogEvent.LogFood) },
                icon = painterResource(R.drawable.ic_add),
                chevron = false,
                modifier = Modifier.testTag("log-food"),
            )
            NavigationRow(
                stringResource(R.string.scan_meal),
                onClick = { onEvent(FoodLogEvent.ScanMeal) },
                icon = painterResource(NutritionR.drawable.ic_camera),
                chevron = false,
                modifier = Modifier.testTag("scan-meal-open"),
            )
            val hint = stringResource(R.string.reads_a_meal_plan_from_a_file_or_photo)
            NavigationRow(
                stringResource(R.string.import_plan),
                onClick = { onEvent(FoodLogEvent.ImportPlan) },
                icon = painterResource(R.drawable.ic_document),
                chevron = false,
                modifier = Modifier.semantics { onClick(hint, null) }.testTag("import-meal-plan"),
            )
        }
    }
}

@Composable
private fun Eaten(food: EatenFood, enabled: Boolean, onDelete: () -> Unit) {
    ActionRow(
        food.label,
        listOf(
            RowAction(
                stringResource(R.string.delete),
                R.drawable.ic_delete,
                "delete-food",
                destructive = true,
                onPick = onDelete,
            )
        ),
        tag = "eaten-${food.id}",
        enabled = enabled,
    ) {
        LabeledValue(food.label, kcalText(food.calories), detail = food.grams?.let { gramsText(it) })
    }
}

/** The calories of the day over its goal, the macros, and what the server makes of them. */
@Composable
private fun Totals(log: FoodLog, onSetGoal: () -> Unit) {
    val goal = log.goal
    GroupedSection(
        footer =
            if (goal == null) stringResource(R.string.set_a_macro_goal_in_settings_body_goal) else log.recommendation
    ) {
        GroupedRow(Modifier.testTag("food-totals")) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
                    Text(
                        wholeNumber(log.totals.calories),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Light,
                        modifier = Modifier.alignByBaseline(),
                    )
                    Text(
                        if (goal == null) stringResource(R.string.kcal)
                        else stringResource(R.string.of_x_kcal, goal.calories.roundToInt()),
                        style = MaterialTheme.typography.bodyLarge,
                        color = KhepriTheme.colors.mutedForeground,
                        modifier = Modifier.alignByBaseline(),
                    )
                }
                if (goal != null) MacroGauge(log.totals.calories, goal.calories, KhepriTheme.colors.dayFood)
                Macros(log.totals, goal)
                log.summary?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = KhepriTheme.colors.mutedForeground,
                    )
                }
            }
        }
        if (goal == null) {
            NavigationRow(
                stringResource(R.string.body_goal),
                onClick = onSetGoal,
                modifier = Modifier.testTag("set-goal"),
            )
        }
    }
}

@Composable
private fun Macros(totals: PlanMacros, goal: PlanMacros?) {
    val macros =
        listOf(
            Triple(R.string.protein_3, totals.proteinG, goal?.proteinG),
            Triple(R.string.fat_3, totals.fatG, goal?.fatG),
            Triple(R.string.carbs_3, totals.carbG, goal?.carbG),
        )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xl),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
    ) {
        macros.forEach { (label, amount, target) ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    if (target == null) gramsText(amount)
                    else stringResource(R.string.x_x_g_2, amount.roundToInt(), target.roundToInt()),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Eyebrow(stringResource(label))
            }
        }
    }
}

@Preview
@Composable
private fun FoodLogPreview() {
    KhepriTheme { FoodLogContent(FoodLogUiState(PageState(Loadable.Content(previewLog))), onEvent = {}) }
}

internal val previewLog =
    FoodLog(
        date = LocalDate.of(2026, 10, 14),
        eaten =
            listOf(
                EatenFood("oats", "Rolled oats", calories = 303.2, grams = 80.0),
                EatenFood("lunch", "Chicken, rice and salad", calories = 642.0),
            ),
        totals = PlanMacros(calories = 945.2, proteinG = 62.4, carbG = 118.0, fatG = 21.7),
        goal = PlanMacros(calories = 2200.0, proteinG = 130.0, carbG = 260.0, fatG = 70.0),
        summary = "1255 kcal under your goal",
        recommendation = "Your goal fits a maintenance phase.",
    )
