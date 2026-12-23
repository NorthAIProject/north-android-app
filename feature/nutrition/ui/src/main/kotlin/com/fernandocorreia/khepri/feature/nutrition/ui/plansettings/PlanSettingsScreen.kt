package com.fernandocorreia.khepri.feature.nutrition.ui.plansettings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import com.fernandocorreia.khepri.core.navigation.ui.HoldSheet
import com.fernandocorreia.khepri.core.ui.ChoiceRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SheetHeader
import com.fernandocorreia.khepri.core.ui.carbTypeName
import com.fernandocorreia.khepri.feature.nutrition.domain.model.CarbTypes
import com.fernandocorreia.khepri.feature.nutrition.ui.components.CarbShare
import com.fernandocorreia.khepri.feature.nutrition.ui.components.ErrorLine
import com.fernandocorreia.khepri.feature.nutrition.ui.components.SheetSave
import com.fernandocorreia.khepri.feature.nutrition.ui.components.Unread
import com.fernandocorreia.khepri.feature.nutrition.ui.plan.OverageQuestion

@Composable
fun PlanSettingsScreen(viewModel: PlanSettingsViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HoldSheet(state.edit.saving)
    PlanSettingsContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun PlanSettingsContent(
    state: PlanSettingsUiState,
    onEvent: (PlanSettingsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().imePadding().testTag("plan-settings-sheet")) {
        SheetHeader(
            stringResource(R.string.plan_settings),
            onCancel = { onEvent(PlanSettingsEvent.Cancel) },
            canCancel = !state.edit.saving,
            confirm = { SheetSave(state.edit.saving, state.canSave, { onEvent(PlanSettingsEvent.Save) }) },
        )
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(KhepriTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
        ) {
            state.edit.error?.let { ErrorLine(it, "plan-settings-error") }
            if (state.carbTypes.isEmpty()) {
                Unread(state.unread, "plan-settings-unread", onRetry = { onEvent(PlanSettingsEvent.Retry) })
            } else {
                Form(state, onEvent)
            }
        }
    }
    OverageQuestion(
        state.edit,
        onSaveAnyway = { onEvent(PlanSettingsEvent.SaveAnyway) },
        onLeaveOut = { onEvent(PlanSettingsEvent.LeaveOut) },
    )
}

@Composable
private fun Form(state: PlanSettingsUiState, onEvent: (PlanSettingsEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg)) {
        KhepriTextField(
            value = state.name,
            onValueChange = { onEvent(PlanSettingsEvent.Name(it)) },
            label = stringResource(R.string.name),
            enabled = !state.edit.saving,
            keyboardOptions =
                KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            modifier = Modifier.testTag("plan-settings-name"),
        )
        GroupedSection(Modifier.selectableGroup(), header = stringResource(R.string.carbs_2)) {
            state.carbTypes.forEach { type ->
                ChoiceRow(
                    carbTypeName(type),
                    selected = state.carbType == type,
                    onClick = { onEvent(PlanSettingsEvent.Carbs(type)) },
                    enabled = !state.edit.saving,
                    modifier = Modifier.testTag("settings-carbs-$type"),
                )
            }
            if (state.carbType == CarbTypes.CUSTOM) {
                CarbShare(
                    state.customPct,
                    { onEvent(PlanSettingsEvent.CustomShare(it)) },
                    enabled = !state.edit.saving,
                )
            }
        }
    }
}

@Preview
@Composable
private fun PlanSettingsPreview() {
    KhepriTheme {
        PlanSettingsContent(PlanSettingsUiState("Training weeks", carbTypes = CarbTypes.PRESETS), onEvent = {})
    }
}
