package com.fernandocorreia.khepri.feature.nutrition.ui.plan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.carbTypeName
import com.fernandocorreia.khepri.core.ui.weekdayName
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlanEdit
import com.fernandocorreia.khepri.feature.nutrition.ui.components.ActionMenu
import com.fernandocorreia.khepri.feature.nutrition.ui.components.LabeledValue
import com.fernandocorreia.khepri.feature.nutrition.ui.components.RowAction
import com.fernandocorreia.khepri.feature.nutrition.ui.components.line
import java.text.NumberFormat

/** The target the plan is built on, its carbs, and what changes either. */
@Composable
internal fun PlanSummary(
    plan: MealPlan,
    enabled: Boolean,
    onEvent: (MealPlanEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    GroupedSection(
        modifier,
        footer =
            stringResource(
                if (plan.isAdvanced) R.string.advanced_each_day_can_have_its_own
                else R.string.easy_every_day_has_the_plans_target_and
            ),
    ) {
        when (val target = plan.target) {
            null ->
                NavigationRow(
                    stringResource(R.string.work_out_your_macro_target_first),
                    onClick = { onEvent(MealPlanEvent.SetGoal) },
                    modifier = Modifier.testTag("meal-plan-goal"),
                )
            else ->
                GroupedRow(Modifier.testTag("meal-plan-target")) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(stringResource(R.string.daily_target), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            target.line(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = KhepriTheme.colors.mutedForeground,
                        )
                    }
                }
        }
        GroupedRow { LabeledValue(stringResource(R.string.carbs_2), plan.carbs()) }
        NavigationRow(
            stringResource(R.string.plan_settings),
            onClick = { onEvent(MealPlanEvent.Settings) },
            chevron = false,
            enabled = enabled && plan.hasTarget,
            modifier = Modifier.testTag("meal-plan-settings"),
        )
        NavigationRow(
            stringResource(if (plan.isAdvanced) R.string.switch_to_easy_2 else R.string.switch_to_advanced),
            onClick = { onEvent(MealPlanEvent.SwitchMode) },
            chevron = false,
            enabled = enabled && plan.hasTarget,
            modifier = Modifier.testTag("meal-plan-switch"),
        )
    }
}

/** "Custom · 40%". */
@Composable
private fun MealPlan.carbs(): String =
    listOfNotNull(carbTypeName(carbType), customCarbPct?.let { percent(it) }).joinToString(" · ")

@Composable
@ReadOnlyComposable
private fun percent(share: Double): String = NumberFormat.getPercentInstance(appLocale()).format(share / WHOLE)

private const val WHOLE = 100

/** The next day of the week for an easy plan; for an advanced one, any it does not have yet. */
@Composable
internal fun AddDay(
    plan: MealPlan,
    enabled: Boolean,
    onEvent: (MealPlanEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = appLocale()
    var open by remember { mutableStateOf(false) }
    val next = plan.freeWeekdays.first()
    GroupedSection(modifier) {
        Box {
            NavigationRow(
                if (plan.isAdvanced) stringResource(R.string.add_a_day)
                else stringResource(R.string.add_x, weekdayName(next, locale)),
                onClick = { if (plan.isAdvanced) open = true else onEvent(addDay(null)) },
                icon = painterResource(R.drawable.ic_add),
                chevron = false,
                enabled = enabled,
                modifier = Modifier.testTag("add-day"),
            )
            ActionMenu(
                open,
                plan.freeWeekdays.map { weekday ->
                    RowAction(
                        weekdayName(weekday, locale),
                        icon = null,
                        tag = "add-day-$weekday",
                        onPick = { onEvent(addDay(weekday)) },
                    )
                },
                onDismiss = { open = false },
            )
        }
    }
}

private fun addDay(weekday: Int?) = MealPlanEvent.Change(MealPlanEdit.AddDay(weekday))

@Preview
@Composable
private fun PlanSummaryPreview() {
    KhepriTheme { PlanSummary(previewPlan, enabled = true, onEvent = {}) }
}
