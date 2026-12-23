package com.fernandocorreia.khepri.feature.training.ui.prescription

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.StepperRow
import com.fernandocorreia.khepri.feature.training.ui.components.SaveButton
import com.fernandocorreia.khepri.feature.training.ui.components.SheetHeader

@Composable
fun PrescriptionScreen(viewModel: PrescriptionViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    PrescriptionContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun PrescriptionContent(
    state: PrescriptionUiState,
    onEvent: (PrescriptionEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    Column(modifier.fillMaxWidth().imePadding().testTag("prescription-sheet")) {
        SheetHeader(
            state.name,
            onCancel = { onEvent(PrescriptionEvent.Cancel) },
            confirm = { SaveButton({ onEvent(PrescriptionEvent.Save) }, enabled = state.canSave) },
        )
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(KhepriTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
        ) {
            KhepriTextField(
                value = state.reps,
                onValueChange = { onEvent(PrescriptionEvent.Reps(it)) },
                label = stringResource(R.string.reps_e_g_8_12_or_amrap),
                enabled = state.isLoaded,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { keyboard?.hide() }),
                modifier = Modifier.testTag("prescription-reps"),
            )
            GroupedSection {
                StepperRow(
                    pluralStringResource(R.plurals.x_sets, state.sets, state.sets),
                    state.sets,
                    PrescriptionUiState.SETS,
                    onChange = { onEvent(PrescriptionEvent.Sets(it)) },
                    tag = "prescription-sets",
                )
                StepperRow(
                    stringResource(R.string.rest_x_s_2, state.restSeconds),
                    state.restSeconds,
                    PrescriptionUiState.REST,
                    onChange = { onEvent(PrescriptionEvent.Rest(it)) },
                    tag = "prescription-rest",
                    step = PrescriptionUiState.REST_STEP,
                )
            }
        }
    }
}

@Preview
@Composable
private fun PrescriptionPreview() {
    KhepriTheme { PrescriptionContent(PrescriptionUiState("Goblet squat", 3, "8-12", 90, true), onEvent = {}) }
}
