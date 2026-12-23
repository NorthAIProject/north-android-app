package com.fernandocorreia.khepri.feature.nutrition.ui.plan

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.PlanMacros
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.weekdayName
import com.fernandocorreia.khepri.feature.nutrition.domain.model.DayStatus
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanDay
import com.fernandocorreia.khepri.feature.nutrition.ui.components.ActionMenu
import com.fernandocorreia.khepri.feature.nutrition.ui.components.MacroGauge
import com.fernandocorreia.khepri.feature.nutrition.ui.components.RowAction
import com.fernandocorreia.khepri.feature.nutrition.ui.components.words
import kotlin.math.roundToInt

/** Names a day, with what it asks for itself, what can be done to it, and where it stands against its target. */
@Composable
internal fun DayHeader(
    plan: MealPlan,
    day: PlanDay,
    enabled: Boolean,
    onEvent: (MealPlanEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = weekdayName(day.weekday, appLocale())
    Column(
        modifier.padding(top = KhepriTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = KhepriTheme.spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) { heading() }) {
                Text(name, style = MaterialTheme.typography.titleLarge)
                day.own.words()?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = KhepriTheme.colors.mutedForeground,
                    )
                }
            }
            DayMenu(name, dayActions(plan, day, onEvent), "day-${day.weekday}", enabled)
        }
        day.status?.let { status -> GroupedSection { Status(status, Modifier.testTag("status-${day.weekday}")) } }
    }
}

@Composable
private fun dayActions(plan: MealPlan, day: PlanDay, onEvent: (MealPlanEvent) -> Unit): List<RowAction> =
    listOfNotNull(
        RowAction(
                stringResource(R.string.change_this_days_target),
                R.drawable.ic_tune,
                "change-day-target",
                onPick = { onEvent(MealPlanEvent.ChangeTarget(day.id)) },
            )
            .takeIf { plan.isAdvanced && plan.hasTarget },
        RowAction(
                stringResource(R.string.remove_day),
                R.drawable.ic_delete,
                "remove-day",
                destructive = true,
                onPick = { onEvent(MealPlanEvent.RemoveDay(day)) },
            )
            .takeIf { plan.days.size > 1 },
    )

@Composable
private fun DayMenu(name: String, actions: List<RowAction>, tag: String, enabled: Boolean) {
    if (actions.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, enabled = enabled, modifier = Modifier.testTag("$tag-options")) {
            Icon(
                painterResource(R.drawable.ic_more),
                stringResource(R.string.exercise_options, name),
                tint = KhepriTheme.colors.mutedForeground,
            )
        }
        ActionMenu(open, actions, onDismiss = { open = false })
    }
}

@Composable
private fun Status(status: DayStatus, modifier: Modifier = Modifier) {
    val colors = KhepriTheme.colors
    GroupedRow(modifier) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
            MacroStatus(R.string.protein_2, colors.dayProtein, status) { it.proteinG }
            MacroStatus(R.string.carbs_2, colors.dayCarb, status) { it.carbG }
            MacroStatus(R.string.fat_2, colors.dayFat, status) { it.fatG }
        }
    }
}

/** One macro of a day: what is taken of its target, and how much is left or over. */
@Composable
private fun MacroStatus(@StringRes label: Int, color: Color, status: DayStatus, macro: (PlanMacros) -> Double) {
    val consumed = macro(status.consumed)
    val target = macro(status.target)
    val over = macro(status.over)
    val isOver = over >= HALF_GRAM
    val amount = if (isOver) over else target - consumed
    val against =
        stringResource(
            if (isOver) R.string.x_x_g_x_g_over else R.string.x_x_g_x_g_left,
            consumed.roundToInt(),
            target.roundToInt(),
            amount.roundToInt(),
        )
    val red = KhepriTheme.colors.destructive
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(label), style = MaterialTheme.typography.bodyMedium)
            Text(
                against,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isOver) red else KhepriTheme.colors.mutedForeground,
            )
        }
        MacroGauge(consumed, target, if (isOver) red else color)
    }
}

private const val HALF_GRAM = 0.5

@Preview
@Composable
private fun DayHeaderPreview() {
    KhepriTheme { DayHeader(previewPlan, previewPlan.days.first(), enabled = true, onEvent = {}) }
}
