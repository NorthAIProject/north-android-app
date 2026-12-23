package com.fernandocorreia.khepri.feature.training.ui.markdone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.navigation.ui.HoldSheet
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.StepperRow
import com.fernandocorreia.khepri.core.ui.description
import com.fernandocorreia.khepri.feature.training.ui.components.SaveButton
import com.fernandocorreia.khepri.feature.training.ui.components.SheetHeader

@Composable
fun MarkDoneScreen(viewModel: MarkDoneViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HoldSheet(state.saving)
    MarkDoneContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun MarkDoneContent(state: MarkDoneUiState, onEvent: (MarkDoneEvent) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().testTag("mark-done-sheet")) {
        SheetHeader(
            stringResource(R.string.mark_as_done),
            onCancel = { onEvent(MarkDoneEvent.Cancel) },
            canCancel = !state.saving,
            confirm = {
                if (state.saving) {
                    CircularProgressIndicator(Modifier.padding(12.dp).size(24.dp), color = KhepriTheme.colors.signal)
                } else {
                    SaveButton({ onEvent(MarkDoneEvent.Save) }, enabled = true)
                }
            },
        )
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(KhepriTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
        ) {
            GroupedSection(
                header = stringResource(R.string.how_long_did_it_take),
                footer = stringResource(R.string.counts_the_day_as_done_without_sets_or),
            ) {
                StepperRow(
                    stringResource(R.string.x_min, state.minutes),
                    state.minutes,
                    MarkDoneUiState.MINUTES,
                    onChange = { onEvent(MarkDoneEvent.Minutes(it)) },
                    tag = "mark-done-minutes",
                    step = MarkDoneUiState.STEP,
                )
            }
            val error = state.error
            if (error != null && error !is AppError.SignedOut) {
                Text(
                    error.description(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = KhepriTheme.colors.destructive,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("mark-done-error"),
                )
            }
        }
    }
}

@Preview
@Composable
private fun MarkDonePreview() {
    KhepriTheme { MarkDoneContent(MarkDoneUiState(), onEvent = {}) }
}
