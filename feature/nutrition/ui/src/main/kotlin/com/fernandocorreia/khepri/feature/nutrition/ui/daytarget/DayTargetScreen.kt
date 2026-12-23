package com.fernandocorreia.khepri.feature.nutrition.ui.daytarget

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.ui.HoldSheet
import com.fernandocorreia.khepri.core.ui.ChoiceRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.NumberField
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SheetHeader
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.carbTypeName
import com.fernandocorreia.khepri.core.ui.weekdayName
import com.fernandocorreia.khepri.feature.nutrition.ui.components.ErrorLine
import com.fernandocorreia.khepri.feature.nutrition.ui.components.SheetSave
import com.fernandocorreia.khepri.feature.nutrition.ui.components.Unread
import com.fernandocorreia.khepri.feature.nutrition.ui.plan.OverageQuestion

@Composable
fun DayTargetScreen(viewModel: DayTargetViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HoldSheet(state.edit.saving)
    DayTargetContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun DayTargetContent(
    state: DayTargetUiState,
    onEvent: (DayTargetEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().imePadding().testTag("day-target-sheet")) {
        SheetHeader(
            state.weekday?.let { weekdayName(it, appLocale()) }.orEmpty(),
            onCancel = { onEvent(DayTargetEvent.Cancel) },
            canCancel = !state.edit.saving,
            confirm = { SheetSave(state.edit.saving, state.canSave, { onEvent(DayTargetEvent.Save) }) },
        )
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(KhepriTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md),
        ) {
            state.edit.error?.let { ErrorLine(it, "day-target-error") }
            if (state.weekday == null) {
                Unread(state.unread, "day-target-unread", onRetry = { onEvent(DayTargetEvent.Retry) })
            } else {
                Form(state, onEvent)
            }
        }
    }
    OverageQuestion(
        state.edit,
        onSaveAnyway = { onEvent(DayTargetEvent.SaveAnyway) },
        onLeaveOut = { onEvent(DayTargetEvent.LeaveOut) },
    )
}

@Composable
private fun Form(state: DayTargetUiState, onEvent: (DayTargetEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
        GroupedSection(Modifier.selectableGroup(), header = stringResource(R.string.carbs_2)) {
            CarbRule.ALL.forEach { rule ->
                ChoiceRow(
                    rule.title(),
                    selected = state.rule == rule,
                    onClick = { onEvent(DayTargetEvent.Rule(rule)) },
                    enabled = !state.edit.saving,
                    modifier = Modifier.testTag("day-carbs-${rule.key}"),
                )
            }
        }
        if (state.rule == CarbRule.Exact) {
            Grams(R.string.carbs_g, state.carbG, state.limits?.carbG, "day-carbs") {
                onEvent(DayTargetEvent.Carbs(it))
            }
        }
        Grams(R.string.protein_g, state.proteinG, state.limits?.proteinG, "day-protein") {
            onEvent(DayTargetEvent.Protein(it))
        }
        Grams(R.string.fat_g, state.fatG, state.limits?.fatG, "day-fat") { onEvent(DayTargetEvent.Fat(it)) }
        Text(
            stringResource(R.string.leave_blank_to_follow_the_plan_nothing),
            style = MaterialTheme.typography.bodySmall,
            color = KhepriTheme.colors.mutedForeground,
            modifier = Modifier.padding(horizontal = KhepriTheme.spacing.lg),
        )
    }
}

@Composable
private fun CarbRule.title(): String =
    when (this) {
        CarbRule.Plan -> stringResource(R.string.follow_the_plan)
        is CarbRule.Band -> stringResource(R.string.x_day_2, carbTypeName(type))
        CarbRule.Exact -> stringResource(R.string.exact_grams)
    }

/** Grams of one macro, empty to follow the plan, up to [limit]. */
@Composable
private fun Grams(@StringRes label: Int, value: Double?, limit: Double?, tag: String, onChange: (Double?) -> Unit) {
    NumberField(
        value,
        onChange,
        onLeave = {},
        label = stringResource(label),
        placeholder = limit?.let { stringResource(R.string.up_to_x, it.toInt()) },
        modifier = Modifier.testTag(tag),
    )
}

@Preview
@Composable
private fun DayTargetPreview() {
    KhepriTheme { DayTargetContent(DayTargetUiState(weekday = 1, rule = CarbRule.Exact), onEvent = {}) }
}
