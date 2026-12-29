package com.fernandocorreia.khepri.feature.today.ui.body

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.ui.HoldSheet
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.DoneHeader
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.IconLine
import com.fernandocorreia.khepri.core.ui.MenuRow
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.ShrinkingText
import com.fernandocorreia.khepri.core.ui.StepperRow
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.isLargeText
import com.fernandocorreia.khepri.core.ui.numberText
import com.fernandocorreia.khepri.core.ui.oneDecimal
import com.fernandocorreia.khepri.feature.today.domain.model.Body
import com.fernandocorreia.khepri.feature.today.domain.model.SoreArea
import com.fernandocorreia.khepri.feature.today.ui.quickadd.AddActionRow
import java.time.LocalDate

@Composable
fun BodyScreen(viewModel: BodyViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HoldSheet(state.isSaving)
    BodyContent(state, viewModel::onEvent, modifier)
}

/** iOS `BodySheet`: weight and height, soreness, target weight and blood pressure. */
@Composable
internal fun BodyContent(state: BodyUiState, onEvent: (BodyEvent) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().imePadding().testTag("body-sheet")) {
        DoneHeader(
            stringResource(R.string.body),
            onDone = { onEvent(BodyEvent.Done) },
            tag = "body-done",
            enabled = !state.isSaving,
        )
        Column(
            Modifier.fillMaxSize()
                .testTag("body-scroll")
                .verticalScroll(rememberScrollState())
                .padding(KhepriTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xl),
        ) {
            GroupedSection {
                NavigationRow(
                    stringResource(R.string.weight_and_height),
                    onClick = { onEvent(BodyEvent.OpenMeasurements) },
                    value = state.body?.weightKg?.let { oneDecimal(it) + stringResource(R.string.kg) },
                    modifier = Modifier.testTag("body-measurements"),
                )
            }
            Soreness(state, onEvent)
            Target(state, onEvent)
            Pressure(state, onEvent)
        }
    }
}

@Composable
private fun Soreness(state: BodyUiState, onEvent: (BodyEvent) -> Unit) {
    val canSave = state.canSave(BodySection.Soreness)
    GroupedSection(header = stringResource(R.string.where_is_it_sore)) {
        MenuRow(
            stringResource(R.string.region),
            regionName(state.region),
            BodyRegion.entries.map { it.key to stringResource(it.label) },
            state.region,
            state.isPickingRegion,
            onOpen = { onEvent(BodyEvent.PickRegion(open = true)) },
            onDismiss = { onEvent(BodyEvent.PickRegion(open = false)) },
            onPick = { onEvent(BodyEvent.Region(it)) },
            tag = "body-region",
        )
        ControlRow {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
                maxItemsInEachRow = if (isLargeText()) 1 else Severities.last,
            ) {
                Severities.forEach { severity ->
                    OutlinedButton(
                        onClick = { onEvent(BodyEvent.Sore(severity)) },
                        enabled = canSave,
                        contentPadding = PaddingValues(horizontal = KhepriTheme.spacing.sm),
                        modifier = Modifier.weight(1f).testTag("body-severity-$severity"),
                    ) {
                        ShrinkingText(severityName(severity), MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        state.body?.soreness.orEmpty().forEach { area ->
            SoreRow(area, canSave) { onEvent(BodyEvent.Clear(area.region)) }
        }
        Note(state.notes[BodySection.Soreness], "body-note-soreness")
    }
}

@Composable
private fun SoreRow(area: SoreArea, canClear: Boolean, onClear: () -> Unit) {
    val clear = stringResource(R.string.clear)
    val spoken = "$clear, ${regionName(area.region)}"
    ControlRow {
        Row(
            horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                soreText(area),
                Modifier.weight(1f),
                color = KhepriTheme.colors.foreground,
                style = MaterialTheme.typography.bodyLarge,
            )
            TextButton(
                onClick = onClear,
                enabled = canClear,
                modifier = Modifier.semantics { contentDescription = spoken }.testTag("body-clear-${area.region}"),
            ) {
                Text(clear)
            }
        }
    }
}

@Composable
private fun Target(state: BodyUiState, onEvent: (BodyEvent) -> Unit) {
    GroupedSection(header = stringResource(R.string.target_weight)) {
        ControlRow {
            KhepriTextField(
                value = state.target ?: numberText(state.body?.targetWeightKg, appLocale()),
                onValueChange = { onEvent(BodyEvent.Target(it)) },
                label = stringResource(R.string.kg_2),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                modifier = Modifier.testTag("body-target"),
            )
        }
        AddActionRow(
            stringResource(R.string.save_target),
            { onEvent(BodyEvent.SaveTarget) },
            enabled = state.canSaveTarget,
            tag = "body-save-target",
        )
        Note(state.notes[BodySection.Target], "body-note-target")
    }
}

@Composable
private fun Pressure(state: BodyUiState, onEvent: (BodyEvent) -> Unit) {
    GroupedSection(header = stringResource(R.string.blood_pressure)) {
        StepperRow(
            stringResource(R.string.systolic_x, state.systolic),
            state.systolic,
            SystolicMmHg,
            { onEvent(BodyEvent.Systolic(it)) },
            "body-systolic",
        )
        StepperRow(
            stringResource(R.string.diastolic_x, state.diastolic),
            state.diastolic,
            DiastolicMmHg,
            { onEvent(BodyEvent.Diastolic(it)) },
            "body-diastolic",
        )
        AddActionRow(
            stringResource(R.string.save_reading),
            { onEvent(BodyEvent.SavePressure) },
            enabled = state.canSavePressure,
            tag = "body-save-pressure",
        )
        Note(state.notes[BodySection.Pressure], "body-note-pressure")
    }
}

/**
 * TalkBack says it as it changes: the row is there from the start of a save, as one that only just came is not read.
 */
@Composable
private fun Note(note: BodyNote?, tag: String) {
    if (note == null) return
    ControlRow(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        when (note) {
            BodyNote.Sending ->
                CircularProgressIndicator(
                    Modifier.size(18.dp).testTag("$tag-sending"),
                    color = KhepriTheme.colors.signal,
                    strokeWidth = 2.dp,
                )
            BodyNote.Saved ->
                IconLine(
                    stringResource(R.string.logged_2),
                    R.drawable.ic_check,
                    KhepriTheme.colors.signal,
                    Modifier.testTag(tag),
                )
            is BodyNote.Refused -> ErrorLine(note.error, "$tag-error")
        }
    }
}

@Preview
@Composable
private fun BodyPreview() {
    KhepriTheme {
        BodyContent(
            BodyUiState(
                LocalDate.of(2026, 12, 29),
                body = Body(72.4, 178.0, null, null, 70.0, 2.4, soreness = listOf(SoreArea("quads", 2))),
            ),
            onEvent = {},
        )
    }
}
