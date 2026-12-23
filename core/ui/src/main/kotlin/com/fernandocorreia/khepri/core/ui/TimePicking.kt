package com.fernandocorreia.khepri.core.ui

import android.text.format.DateFormat
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.TimePickerDialogDefaults
import androidx.compose.material3.TimePickerDisplayMode
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import java.time.LocalTime

/** iOS `DatePicker(.hourAndMinute)`: the [label] and the [time]; a tap opens the Material time picker. */
@Composable
public fun TimeRow(
    label: String,
    time: LocalTime,
    onOpen: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    NavigationRow(
        label,
        onClick = onOpen,
        value = timeOfDay(time),
        chevron = false,
        enabled = enabled,
        modifier = modifier.testTag(tag),
    )
}

/**
 * The Material time picker for [time], in the device's 24 h setting, with the switch to typing it (iOS's compact picker
 * takes typing too, and the dial is the hard path for TalkBack and Switch Access); OK sends the picked time.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun TimeDialog(
    title: String,
    time: LocalTime,
    onDismiss: () -> Unit,
    onPick: (LocalTime) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state =
        rememberTimePickerState(time.hour, time.minute, is24Hour = DateFormat.is24HourFormat(LocalContext.current))
    var typing by rememberSaveable { mutableStateOf(false) }
    TimePickerDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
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
        modeToggleButton = {
            TimePickerDialogDefaults.DisplayModeToggle(
                onDisplayModeChange = { typing = !typing },
                displayMode = if (typing) TimePickerDisplayMode.Input else TimePickerDisplayMode.Picker,
                modifier = Modifier.testTag("time-dialog-mode"),
            )
        },
    ) {
        if (typing) TimeInput(state) else TimePicker(state)
    }
}
