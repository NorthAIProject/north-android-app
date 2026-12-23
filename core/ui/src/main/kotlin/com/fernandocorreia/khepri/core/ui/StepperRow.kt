package com.fernandocorreia.khepri.core.ui

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import kotlin.math.roundToInt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * iOS `Stepper`: [label] with minus and plus, a [step] at a time, which stop at the ends of [range] and repeat while
 * held. TalkBack reads one adjustable element (the label, then swipe up or down, or the Increase and Decrease actions),
 * and says the new label after each step (as its state, so it is not read as a percentage). Not [enabled], it only
 * shows its label.
 */
@Composable
public fun StepperRow(
    label: String,
    value: Int,
    range: IntRange,
    onChange: (Int) -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    step: Int = 1,
    enabled: Boolean = true,
) {
    val less = if (enabled) (value - step).coerceIn(range) else value
    val more = if (enabled) (value + step).coerceIn(range) else value
    val decrease = stringResource(R.string.decrease)
    val increase = stringResource(R.string.increase)
    GroupedRow(
        modifier.heightIn(min = 56.dp).testTag(tag).clearAndSetSemantics {
            stateDescription = label
            liveRegion = LiveRegionMode.Polite
            if (!enabled) {
                disabled()
                return@clearAndSetSemantics
            }
            progressBarRangeInfo =
                ProgressBarRangeInfo(
                    value.toFloat(),
                    range.first.toFloat()..range.last.toFloat(),
                    steps = (range.last - range.first) / step - 1,
                )
            setProgress { target ->
                val steps = ((target - range.first) / step).roundToInt()
                onChange((range.first + steps * step).coerceIn(range))
                true
            }
            customActions =
                listOf(
                    CustomAccessibilityAction(increase) { (more != value).also { if (it) onChange(more) } },
                    CustomAccessibilityAction(decrease) { (less != value).also { if (it) onChange(less) } },
                )
        }
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (enabled) KhepriTheme.colors.foreground else KhepriTheme.colors.mutedForeground,
            modifier = Modifier.weight(1f),
        )
        StepButton(R.drawable.ic_remove, less != value, { onChange(less) })
        StepButton(R.drawable.ic_add, more != value, { onChange(more) })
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
private const val FIRST_REPEAT_MS = 400L
private const val REPEAT_MS = 90L
