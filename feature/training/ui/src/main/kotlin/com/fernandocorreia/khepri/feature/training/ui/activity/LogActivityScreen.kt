package com.fernandocorreia.khepri.feature.training.ui.activity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.ui.HoldSheet
import com.fernandocorreia.khepri.core.ui.DateDialog
import com.fernandocorreia.khepri.core.ui.DateRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.MenuRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.StepperRow
import com.fernandocorreia.khepri.core.ui.TimeDialog
import com.fernandocorreia.khepri.core.ui.TimeRow
import com.fernandocorreia.khepri.core.ui.catalogWords
import com.fernandocorreia.khepri.core.ui.description
import com.fernandocorreia.khepri.feature.training.domain.model.ActivityKind
import com.fernandocorreia.khepri.feature.training.ui.components.SaveButton
import com.fernandocorreia.khepri.feature.training.ui.components.SheetHeader
import java.time.LocalDateTime

@Composable
fun LogActivityScreen(viewModel: LogActivityViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HoldSheet(state.saving)
    LogActivityContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun LogActivityContent(
    state: LogActivityUiState,
    onEvent: (LogActivityEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().imePadding().testTag("log-activity-sheet")) {
        SheetHeader(
            stringResource(R.string.log_activity),
            onCancel = { onEvent(LogActivityEvent.Cancel) },
            canCancel = !state.saving,
            confirm = {
                if (state.saving) {
                    CircularProgressIndicator(Modifier.padding(12.dp).size(24.dp), color = KhepriTheme.colors.signal)
                } else {
                    SaveButton({ onEvent(LogActivityEvent.Save) }, enabled = state.canSave)
                }
            },
        )
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(KhepriTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
        ) {
            GroupedSection {
                Kind(state, onEvent)
                Started(state, onEvent)
                StepperRow(
                    stringResource(R.string.x_min, state.minutes),
                    state.minutes,
                    LogActivityUiState.MINUTES,
                    onChange = { onEvent(LogActivityEvent.Minutes(it)) },
                    tag = "log-minutes",
                    step = LogActivityUiState.MINUTES_STEP,
                )
            }
            KhepriTextField(
                value = state.distance,
                onValueChange = { onEvent(LogActivityEvent.Distance(it)) },
                label = stringResource(R.string.distance_km_optional),
                error = if (state.isDistanceValid) null else stringResource(R.string.enter_a_number_above_zero),
                enabled = !state.saving,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.testTag("log-distance"),
            )
            state.error?.let {
                Text(
                    it.description(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = KhepriTheme.colors.destructive,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("log-error"),
                )
            }
            if (state.canRetry) {
                TextButton({ onEvent(LogActivityEvent.Retry) }, Modifier.testTag("log-retry")) {
                    Text(stringResource(R.string.try_again))
                }
            }
        }
    }
}

@Composable
private fun Kind(state: LogActivityUiState, onEvent: (LogActivityEvent) -> Unit) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    // One category at a time, whatever order the server sends them in.
    val kinds = state.kinds.groupBy { it.category }.values.flatten()
    val categories = state.kinds.associate { it.code to it.category }
    MenuRow(
        stringResource(R.string.activity),
        kinds.firstOrNull { it.code == state.code }?.name ?: stringResource(R.string.choose),
        kinds.map { it.code to it.name },
        state.code,
        isOpen,
        onOpen = { isOpen = true },
        onDismiss = { isOpen = false },
        onPick = {
            isOpen = false
            onEvent(LogActivityEvent.Kind(it))
        },
        tag = "log-kind",
        groupOf = { code -> categories[code]?.let(::catalogWords) },
    )
}

private enum class Picking {
    Date,
    Time,
}

@Composable
private fun Started(state: LogActivityUiState, onEvent: (LogActivityEvent) -> Unit) {
    var picking by rememberSaveable { mutableStateOf<Picking?>(null) }
    val start = state.startedAt
    DateRow(stringResource(R.string.date), start.toLocalDate(), { picking = Picking.Date }, "log-date")
    TimeRow(stringResource(R.string.start_time), start.toLocalTime(), { picking = Picking.Time }, "log-time")
    when (picking) {
        Picking.Date ->
            DateDialog(
                start.toLocalDate(),
                latest = state.now.toLocalDate(),
                onDismiss = { picking = null },
                onPick = {
                    picking = null
                    onEvent(LogActivityEvent.Date(it))
                },
            )
        Picking.Time ->
            TimeDialog(
                stringResource(R.string.start_time),
                start.toLocalTime(),
                onDismiss = { picking = null },
                onPick = {
                    picking = null
                    onEvent(LogActivityEvent.Time(it))
                },
            )
        null -> Unit
    }
}

@Preview
@Composable
private fun LogActivityPreview() {
    val now = LocalDateTime.of(2026, 10, 14, 18, 0)
    val run = ActivityKind("running", "Running", "cardio")
    KhepriTheme {
        LogActivityContent(
            LogActivityUiState(now.minusHours(1), now, listOf(run), code = "running", distance = "5,2"),
            onEvent = {},
        )
    }
}
