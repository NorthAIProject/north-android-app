package com.fernandocorreia.khepri.feature.training.ui.intake

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.navigation.ui.HoldSheet
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.MenuRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.StepperRow
import com.fernandocorreia.khepri.core.ui.SwitchRow
import com.fernandocorreia.khepri.core.ui.description
import com.fernandocorreia.khepri.feature.training.ui.components.SaveButton
import com.fernandocorreia.khepri.feature.training.ui.components.SheetHeader
import com.fernandocorreia.khepri.feature.training.ui.components.WeekdayChips

/** The questions a plan is built from. */
@Composable
fun IntakeScreen(viewModel: IntakeViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HoldSheet(state.creating)
    IntakeContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun IntakeContent(state: IntakeUiState, onEvent: (IntakeEvent) -> Unit, modifier: Modifier = Modifier) {
    val scroll = rememberScrollState()
    // It is under the last question, and Create is at the top.
    LaunchedEffect(state.error) {
        if (state.error != null) {
            withFrameNanos {}
            scroll.animateScrollTo(scroll.maxValue)
        }
    }
    Box(modifier.fillMaxSize().imePadding().testTag("intake-sheet")) {
        Column {
            SheetHeader(
                stringResource(R.string.new_plan),
                onCancel = { onEvent(IntakeEvent.Cancel) },
                canCancel = !state.creating,
                confirm = {
                    SaveButton(
                        { onEvent(IntakeEvent.Create) },
                        enabled = state.canCreate,
                        label = stringResource(R.string.create),
                    )
                },
            )
            Column(
                Modifier.fillMaxSize().verticalScroll(scroll).padding(KhepriTheme.spacing.lg),
                verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xl),
            ) {
                Goal(state, onEvent)
                Rhythm(state, onEvent)
                GroupedSection(
                    header = stringResource(R.string.which_days),
                    footer = stringResource(R.string.optional_the_days_you_pick_set_how_many),
                ) {
                    GroupedRow { WeekdayChips(state.form.weekdays, { onEvent(IntakeEvent.Weekday(it)) }) }
                }
                GroupedSection(
                    header = stringResource(R.string.equipment),
                    footer = stringResource(R.string.leave_everything_off_for_bodyweight_only),
                ) {
                    EQUIPMENT.forEach { (value, label) ->
                        SwitchRow(
                            stringResource(label),
                            value in state.form.equipment,
                            { onEvent(IntakeEvent.Equipment(value, it)) },
                            Modifier.testTag("equipment-${value.replace(' ', '-')}"),
                        )
                    }
                }
                Limitations(state, onEvent)
                state.error?.takeUnless { it is AppError.SignedOut }?.let { ErrorLine(it) }
            }
        }
        if (state.creating) Building(Modifier.align(Alignment.Center))
    }
}

@Composable
private fun Goal(state: IntakeUiState, onEvent: (IntakeEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
        KhepriTextField(
            value = state.form.goal,
            onValueChange = { onEvent(IntakeEvent.Goal(it)) },
            label = stringResource(R.string.what_are_you_training_for),
            singleLine = false,
            minLines = 2,
            maxLines = 4,
            enabled = !state.creating,
            keyboardOptions = SENTENCES,
            modifier = Modifier.testTag("intake-goal"),
        )
        Text(
            stringResource(R.string.a_race_getting_stronger_feeling_better),
            style = MaterialTheme.typography.bodySmall,
            color = KhepriTheme.colors.mutedForeground,
            modifier = Modifier.padding(horizontal = KhepriTheme.spacing.lg),
        )
    }
}

/** How trained they are, how often and how long. */
@Composable
private fun Rhythm(state: IntakeUiState, onEvent: (IntakeEvent) -> Unit) {
    var isOpen by remember { mutableStateOf(false) }
    val experience = EXPERIENCE.map { it.value to stringResource(it.label) }
    GroupedSection {
        MenuRow(
            stringResource(R.string.experience),
            experience.firstOrNull { it.first == state.form.experience }?.second ?: state.form.experience,
            experience,
            state.form.experience,
            isOpen,
            onOpen = { isOpen = true },
            onDismiss = { isOpen = false },
            onPick = {
                isOpen = false
                onEvent(IntakeEvent.Experience(it))
            },
            tag = "intake-experience",
        )
        StepperRow(
            stringResource(R.string.x_days_a_week, state.trainingDays),
            state.trainingDays,
            IntakeUiState.DAYS,
            onChange = { onEvent(IntakeEvent.Days(it)) },
            tag = "intake-days",
            enabled = state.form.weekdays.isEmpty(),
        )
        StepperRow(
            stringResource(R.string.x_minutes_a_session, state.form.sessionMinutes),
            state.form.sessionMinutes,
            IntakeUiState.MINUTES,
            onChange = { onEvent(IntakeEvent.Minutes(it)) },
            tag = "intake-minutes",
            step = IntakeUiState.MINUTES_STEP,
        )
    }
}

@Composable
private fun Limitations(state: IntakeUiState, onEvent: (IntakeEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
        Eyebrow(
            stringResource(R.string.anything_to_work_around),
            Modifier.padding(horizontal = KhepriTheme.spacing.lg).semantics { heading() },
        )
        KhepriTextField(
            value = state.form.limitations,
            onValueChange = { onEvent(IntakeEvent.Limitations(it)) },
            label = stringResource(R.string.injuries_limits_preferences),
            singleLine = false,
            minLines = 2,
            maxLines = 4,
            enabled = !state.creating,
            keyboardOptions = SENTENCES,
            modifier = Modifier.testTag("intake-limitations"),
        )
    }
}

@Composable
private fun ErrorLine(error: AppError) {
    Text(
        error.description(),
        style = MaterialTheme.typography.bodyMedium,
        color = KhepriTheme.colors.destructive,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("intake-error"),
    )
}

@Composable
private fun Building(modifier: Modifier = Modifier) {
    Surface(
        modifier
            .padding(KhepriTheme.spacing.lg)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .testTag("intake-building"),
        shape = MaterialTheme.shapes.medium,
        color = KhepriTheme.colors.card,
        contentColor = KhepriTheme.colors.cardForeground,
        shadowElevation = 8.dp,
    ) {
        Column(
            Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircularProgressIndicator(color = KhepriTheme.colors.signal)
            Text(
                stringResource(R.string.building_your_plan),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(R.string.this_can_take_up_to_a_minute),
                style = MaterialTheme.typography.bodyMedium,
                color = KhepriTheme.colors.mutedForeground,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private val SENTENCES = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)

@Preview
@Composable
private fun IntakePreview() {
    KhepriTheme { IntakeContent(IntakeUiState(), onEvent = {}) }
}

@Preview
@Composable
private fun IntakeBuildingPreview() {
    KhepriTheme { IntakeContent(IntakeUiState(creating = true), onEvent = {}) }
}
