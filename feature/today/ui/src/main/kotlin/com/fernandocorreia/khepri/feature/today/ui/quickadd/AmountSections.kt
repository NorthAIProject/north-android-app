package com.fernandocorreia.khepri.feature.today.ui.quickadd

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.AddButton
import com.fernandocorreia.khepri.core.ui.AmountField
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.FieldAndButton
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.MenuRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.StepperRow
import com.fernandocorreia.khepri.core.ui.isLargeText
import com.fernandocorreia.khepri.feature.today.domain.model.DayAmounts
import com.fernandocorreia.khepri.feature.today.domain.model.DayEntry
import java.time.LocalDate

@Composable
internal fun WaterSection(state: QuickAddUiState, onEvent: (QuickAddEvent) -> Unit, modifier: Modifier = Modifier) {
    val canAdd = state.canAdd(AddSection.Water)
    GroupedSection(modifier, header = stringResource(R.string.water)) {
        ControlRow {
            // Side by side, as iOS; large text wraps them.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
                maxItemsInEachRow = if (isLargeText()) 2 else WaterPresets.size,
            ) {
                WaterPresets.forEach { ml ->
                    OutlinedButton(
                        onClick = { onEvent(QuickAddEvent.Add(DayEntry.Water(ml))) },
                        enabled = canAdd,
                        contentPadding = PaddingValues(horizontal = KhepriTheme.spacing.sm),
                        modifier = Modifier.weight(1f).testTag("water-$ml"),
                    ) {
                        Text(stringResource(R.string.x_ml, ml))
                    }
                }
            }
        }
        ControlRow {
            FieldAndButton(
                field = { width ->
                    AmountField(
                        state.form.water,
                        stringResource(R.string.ml),
                        { onEvent(QuickAddEvent.WaterText(it)) },
                        "water-amount",
                        width,
                    )
                },
                button = {
                    AddButton(
                        stringResource(R.string.add),
                        { onEvent(QuickAddEvent.AddTyped(AddSection.Water)) },
                        enabled = canAdd && state.form.waterMl != null,
                        tag = "water-add",
                    )
                },
            )
        }
        NoteRow(AddSection.Water, state.notes[AddSection.Water])
    }
}

@Composable
internal fun CaffeineSection(state: QuickAddUiState, onEvent: (QuickAddEvent) -> Unit, modifier: Modifier = Modifier) {
    val canAdd = state.canAdd(AddSection.Caffeine)
    GroupedSection(modifier, header = stringResource(R.string.caffeine)) {
        CaffeinePreset.entries.forEach { preset ->
            GroupedRow(
                Modifier.testTag("caffeine-${preset.key}"),
                onClick = { onEvent(QuickAddEvent.Add(DayEntry.Caffeine(preset.key))) },
                enabled = canAdd,
            ) {
                Text(
                    stringResource(preset.label),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (canAdd) KhepriTheme.colors.signal else KhepriTheme.colors.mutedForeground,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    stringResource(R.string.x_mg, preset.mg),
                    style = MaterialTheme.typography.bodyMedium,
                    color = KhepriTheme.colors.mutedForeground,
                )
            }
        }
        ControlRow { OtherDrink(state.form, canAdd, onEvent) }
        NoteRow(AddSection.Caffeine, state.notes[AddSection.Caffeine])
    }
}

/** A drink the presets do not cover: its milligrams, and a name if wanted. */
@Composable
private fun OtherDrink(form: QuickAddForm, canAdd: Boolean, onEvent: (QuickAddEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
        AmountField(
            form.caffeine,
            stringResource(R.string.mg),
            { onEvent(QuickAddEvent.CaffeineText(it)) },
            "caffeine-amount",
        )
        FieldAndButton(
            field = { width ->
                KhepriTextField(
                    value = form.drink,
                    onValueChange = { onEvent(QuickAddEvent.DrinkName(it)) },
                    label = stringResource(R.string.name_optional),
                    keyboardOptions =
                        KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    modifier = width.testTag("caffeine-name"),
                )
            },
            button = {
                AddButton(
                    stringResource(R.string.add),
                    { onEvent(QuickAddEvent.AddTyped(AddSection.Caffeine)) },
                    enabled = canAdd && form.caffeineMg != null,
                    tag = "caffeine-add",
                )
            },
        )
    }
}

@Composable
internal fun SupplementSection(
    state: QuickAddUiState,
    onEvent: (QuickAddEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val form = state.form
    val canAdd = state.canAdd(AddSection.Supplements)
    val names = SupplementPreset.entries.map { it.key to stringResource(it.label) }
    GroupedSection(modifier, header = stringResource(R.string.supplements)) {
        MenuRow(
            stringResource(R.string.supplement),
            names.find { it.first == form.supplement }?.second.orEmpty(),
            names,
            form.supplement,
            state.picker == AddPicker.Supplement,
            onOpen = { onEvent(QuickAddEvent.Show(AddPicker.Supplement)) },
            onDismiss = { onEvent(QuickAddEvent.Show(null)) },
            onPick = { onEvent(QuickAddEvent.SupplementPicked(it)) },
            tag = "supplement",
        )
        StepperRow(
            stringResource(R.string.how_many_x, form.count),
            form.count,
            DayAmounts.Supplements,
            { onEvent(QuickAddEvent.SupplementCount(it)) },
            "supplement-count",
        )
        AddActionRow(
            stringResource(R.string.log_supplement),
            { onEvent(QuickAddEvent.AddTyped(AddSection.Supplements)) },
            canAdd,
            "supplement-log",
        )
        NoteRow(AddSection.Supplements, state.notes[AddSection.Supplements])
    }
}

@Composable
internal fun ScreenTimeSection(
    state: QuickAddUiState,
    onEvent: (QuickAddEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hours = state.screenTime / HOUR
    val minutes = state.screenTime % HOUR
    fun change(hours: Int, minutes: Int) {
        // A day has 24 hours, and no minutes over.
        val total = (hours * HOUR + minutes).coerceAtMost(DAY_HOURS * HOUR)
        onEvent(QuickAddEvent.ScreenTimeSet(total))
    }
    GroupedSection(
        modifier,
        header = stringResource(R.string.screen_time_today),
        footer = stringResource(R.string.android_keeps_screen_time),
    ) {
        StepperRow(
            stringResource(R.string.hours_x, hours),
            hours,
            0..DAY_HOURS,
            { change(it, minutes) },
            "screen-hours",
        )
        StepperRow(
            stringResource(R.string.minutes_x, minutes),
            minutes,
            0..maxOf(LAST_MINUTES, minutes),
            { change(hours, onStep(from = minutes, to = it)) },
            "screen-minutes",
            step = MINUTE_STEP,
            enabled = hours < DAY_HOURS,
        )
        AddActionRow(
            stringResource(R.string.save_screen_time),
            { onEvent(QuickAddEvent.AddTyped(AddSection.ScreenTime)) },
            state.canSaveScreenTime,
            "screen-save",
        )
        NoteRow(AddSection.ScreenTime, state.notes[AddSection.ScreenTime])
    }
}

/** The day may hold any minute, 17 say: a tap goes to the step beside it, 15 or 20. */
private fun onStep(from: Int, to: Int): Int =
    if (to > from) to / MINUTE_STEP * MINUTE_STEP else (to + MINUTE_STEP - 1) / MINUTE_STEP * MINUTE_STEP

private const val HOUR = 60
private const val DAY_HOURS = 24
private const val MINUTE_STEP = 5
private const val LAST_MINUTES = 55

@Preview
@Composable
private fun WaterSectionPreview() {
    KhepriTheme { WaterSection(QuickAddUiState(LocalDate.of(2026, 12, 23)), onEvent = {}) }
}
