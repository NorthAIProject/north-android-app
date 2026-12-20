package com.fernandocorreia.khepri.feature.settings.ui.notifications

import android.text.format.DateFormat
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.TimePickerDialogDefaults
import androidx.compose.material3.TimePickerDisplayMode
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.timeOfDay
import com.fernandocorreia.khepri.feature.settings.ui.R as SettingsR
import java.time.LocalTime
import kotlin.math.roundToInt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * iOS `Picker` in a form (`HourPicker`, the stats digest): the [label] and the chosen [value], read by TalkBack as a
 * drop-down list; a tap opens a menu of [options] anchored at the value's end, scrolled to the chosen one, which is
 * marked. [open] and the choice live in the page's state.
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
    Box(modifier) {
        NavigationRow(
            label,
            onClick = onOpen,
            value = value,
            chevron = false,
            modifier = Modifier.semantics { role = Role.DropdownList }.testTag(tag),
        )
        Box(Modifier.align(Alignment.TopEnd)) {
            Menu(open, onDismiss) {
                options.forEachIndexed { index, (option, text) ->
                    MenuItem(text, option == chosen, { onPick(option) }, "$tag-$index")
                }
            }
        }
    }
}

/** The menu's own window, at most [MENU_MAX_HEIGHT] tall, one choice of several, its tags readable by Maestro. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun Menu(open: Boolean, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    DropdownMenu(
        expanded = open,
        onDismissRequest = onDismiss,
        modifier = Modifier.heightIn(max = MENU_MAX_HEIGHT).semantics { testTagsAsResourceId = true },
    ) {
        Column(Modifier.selectableGroup()) { content() }
    }
}

@Composable
private fun MenuItem(text: String, chosen: Boolean, onClick: () -> Unit, tag: String) {
    val requester = remember { BringIntoViewRequester() }
    if (chosen) {
        LaunchedEffect(Unit) {
            withFrameNanos {}
            requester.bringIntoView()
        }
    }
    DropdownMenuItem(
        text = { Text(text) },
        onClick = onClick,
        leadingIcon = { RadioButton(selected = chosen, onClick = null) },
        modifier =
            Modifier.bringIntoViewRequester(requester)
                .semantics {
                    selected = chosen
                    role = Role.RadioButton
                }
                .testTag(tag),
    )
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

/**
 * The Material time picker for [time], in the device's 24 h setting, with the switch to typing it (iOS's compact picker
 * takes typing too, and the dial is the hard path for TalkBack and Switch Access); OK sends the picked time.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimeDialog(title: String, time: LocalTime, onDismiss: () -> Unit, onPick: (LocalTime) -> Unit) {
    val state =
        rememberTimePickerState(time.hour, time.minute, is24Hour = DateFormat.is24HourFormat(LocalContext.current))
    var typing by rememberSaveable { mutableStateOf(false) }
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

/**
 * iOS `Stepper`: [label] with minus and plus, which stop at the ends of [range] and repeat while held. TalkBack reads
 * one adjustable element (the label, then swipe up or down, or the Increase and Decrease actions), and says the new
 * label after each step (as its state, so it is not read as a percentage).
 */
@Composable
internal fun StepperRow(
    label: String,
    value: Int,
    range: IntRange,
    onChange: (Int) -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val decrease = stringResource(R.string.decrease)
    val increase = stringResource(R.string.increase)
    GroupedRow(
        modifier.heightIn(min = 56.dp).testTag(tag).clearAndSetSemantics {
            stateDescription = label
            liveRegion = LiveRegionMode.Polite
            progressBarRangeInfo =
                ProgressBarRangeInfo(
                    value.toFloat(),
                    range.first.toFloat()..range.last.toFloat(),
                    steps = range.last - range.first - 1,
                )
            setProgress { target ->
                onChange(target.roundToInt().coerceIn(range))
                true
            }
            customActions =
                listOf(
                    CustomAccessibilityAction(increase) { (value < range.last).also { if (it) onChange(value + 1) } },
                    CustomAccessibilityAction(decrease) { (value > range.first).also { if (it) onChange(value - 1) } },
                )
        }
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            color = KhepriTheme.colors.foreground,
            modifier = Modifier.weight(1f),
        )
        StepButton(SettingsR.drawable.ic_remove, value > range.first, { onChange(value - 1) })
        StepButton(SettingsR.drawable.ic_add, value < range.last, { onChange(value + 1) })
    }
}

/**
 * A 48 dp round button: a tap steps once on release; held past [FIRST_REPEAT_MS] it steps every [REPEAT_MS] until let
 * go, or until it reaches the end of the range, where the press still lets go of its ripple. A scroll that starts on it
 * steps nothing. A hardware keyboard reaches it too (Enter, Space, the D-pad centre).
 */
@Composable
private fun StepButton(icon: Int, enabled: Boolean, onStep: () -> Unit, modifier: Modifier = Modifier) {
    val step by rememberUpdatedState(onStep)
    val canStep by rememberUpdatedState(enabled)
    val presses = remember { MutableInteractionSource() }
    Box(
        modifier
            .size(48.dp)
            .clip(CircleShape)
            .indication(presses, ripple())
            .onKeyEvent { event ->
                val activates = event.type == KeyEventType.KeyUp && event.key in ACTIVATING_KEYS
                if (enabled && activates) step()
                enabled && activates
            }
            .focusable(enabled, presses)
            .pointerInput(Unit) {
                coroutineScope {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        if (!canStep) return@awaitEachGesture
                        val press = PressInteraction.Press(down.position)
                        presses.tryEmit(press)
                        var repeated = false
                        val repeating = launch {
                            delay(FIRST_REPEAT_MS)
                            repeated = true
                            while (isActive && canStep) {
                                step()
                                delay(REPEAT_MS)
                            }
                        }
                        var up: PointerInputChange? = null
                        try {
                            up = waitForUpOrCancellation()
                        } finally {
                            repeating.cancel()
                            presses.tryEmit(
                                if (up != null) PressInteraction.Release(press) else PressInteraction.Cancel(press)
                            )
                        }
                        if (up != null && !repeated && canStep) step()
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            tint = if (enabled) KhepriTheme.colors.foreground else KhepriTheme.colors.mutedForeground,
        )
    }
}

private val ACTIVATING_KEYS = setOf(Key.Enter, Key.NumPadEnter, Key.Spacebar, Key.DirectionCenter)
private val HOURS = 0..23
private val MENU_MAX_HEIGHT = 336.dp
private const val FIRST_REPEAT_MS = 400L
private const val REPEAT_MS = 90L
