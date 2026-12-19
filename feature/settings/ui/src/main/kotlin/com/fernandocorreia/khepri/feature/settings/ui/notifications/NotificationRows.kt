package com.fernandocorreia.khepri.feature.settings.ui.notifications

import android.text.format.DateFormat
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.timeOfDay
import com.fernandocorreia.khepri.feature.settings.ui.R as SettingsR
import java.time.LocalTime

/**
 * iOS `Picker` in a form (`HourPicker`, the stats digest): the [label] and the chosen [value]; a tap opens a menu of
 * [options] under the row, the chosen one marked. [open] and the choice live in the page's state.
 */
@Composable
internal fun <T> MenuRow(
    label: String,
    value: String,
    options: List<Pair<T, String>>,
    chosen: T?,
    open: Boolean,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    onPick: (T) -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()
    val row = with(LocalDensity.current) { MENU_ITEM_HEIGHT.roundToPx() }
    val chosenAt = options.indexOfFirst { it.first == chosen }
    LaunchedEffect(open) { if (open && chosenAt > 0) scroll.scrollTo((chosenAt - 1) * row) }
    Box(modifier) {
        NavigationRow(label, onClick = onOpen, value = value, chevron = false, modifier = Modifier.testTag(tag))
        Box(Modifier.align(Alignment.TopEnd)) {
            Menu(open, onDismiss, scroll) {
                options.forEachIndexed { index, (option, text) ->
                    DropdownMenuItem(
                        text = { Text(text) },
                        onClick = { onPick(option) },
                        leadingIcon = { RadioButton(selected = option == chosen, onClick = null) },
                        modifier =
                            Modifier.heightIn(min = MENU_ITEM_HEIGHT)
                                .semantics {
                                    selected = option == chosen
                                    role = Role.RadioButton
                                }
                                .testTag("$tag-$index"),
                    )
                }
            }
        }
    }
}

/** The menu's own window, at most [MENU_MAX_HEIGHT] tall, with its rows' tags readable by Maestro. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun Menu(open: Boolean, onDismiss: () -> Unit, scroll: ScrollState, content: @Composable () -> Unit) {
    DropdownMenu(
        expanded = open,
        onDismissRequest = onDismiss,
        scrollState = scroll,
        modifier = Modifier.heightIn(max = MENU_MAX_HEIGHT).semantics { testTagsAsResourceId = true },
    ) {
        content()
    }
}

/** A whole local hour, 0 to 23, labelled as the app writes a time ("08:00", "8:00 AM"). iOS `HourPicker`. */
@Composable
internal fun HourRow(
    label: String,
    hour: Int,
    open: Boolean,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    onPick: (Int) -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val hours = HOURS.map { it to timeOfDay(LocalTime.of(it, 0)) }
    MenuRow(
        label = label,
        value = hours.getOrNull(hour)?.second.orEmpty(),
        options = hours,
        chosen = hour,
        open = open,
        onOpen = onOpen,
        onDismiss = onDismiss,
        onPick = onPick,
        tag = tag,
        modifier = modifier,
    )
}

/** iOS `DatePicker(.hourAndMinute)`: the [label] and the [time]; a tap opens the Material time picker. */
@Composable
internal fun TimeRow(label: String, time: LocalTime, onOpen: () -> Unit, tag: String, modifier: Modifier = Modifier) {
    NavigationRow(label, onClick = onOpen, value = timeOfDay(time), chevron = false, modifier = modifier.testTag(tag))
}

/** The Material time picker for [time], in the device's 24 h setting; OK sends the picked time to [onPick]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimeDialog(title: String, time: LocalTime, onDismiss: () -> Unit, onPick: (LocalTime) -> Unit) {
    val state =
        rememberTimePickerState(time.hour, time.minute, is24Hour = DateFormat.is24HourFormat(LocalContext.current))
    TimePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { onPick(LocalTime.of(state.hour, state.minute)) },
                modifier = Modifier.testTag("time-dialog-ok"),
            ) {
                Text(stringResource(R.string.ok))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        title = { Text(title, style = MaterialTheme.typography.labelLarge) },
    ) {
        TimePicker(state)
    }
}

/** iOS `Stepper`: [label] with minus and plus, which stop at the ends of [range]. */
@Composable
internal fun StepperRow(
    label: String,
    value: Int,
    range: IntRange,
    onChange: (Int) -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    GroupedRow(modifier.heightIn(min = 56.dp).testTag(tag)) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            color = KhepriTheme.colors.foreground,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = { onChange(value - 1) },
            enabled = value > range.first,
            modifier = Modifier.testTag("$tag-decrease"),
        ) {
            Icon(painterResource(SettingsR.drawable.ic_remove), contentDescription = stringResource(R.string.decrease))
        }
        IconButton(
            onClick = { onChange(value + 1) },
            enabled = value < range.last,
            modifier = Modifier.testTag("$tag-increase"),
        ) {
            Icon(painterResource(SettingsR.drawable.ic_add), contentDescription = stringResource(R.string.increase))
        }
    }
}

private val HOURS = 0..23
private val MENU_ITEM_HEIGHT = 48.dp
private val MENU_MAX_HEIGHT = 336.dp
