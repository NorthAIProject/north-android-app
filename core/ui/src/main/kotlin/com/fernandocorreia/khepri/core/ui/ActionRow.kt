package com.fernandocorreia.khepri.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import kotlinx.coroutines.launch

/**
 * A row of a [GroupedSection] with things to do to it: the button at its end, or touch and hold, opens [actions]; a
 * swipe towards the start runs the destructive one, and a swipe towards the end runs [onSwipeToEnd], one of them, when
 * there is one. A tap runs [onClick] when there is one, as a [role]. [name] says to TalkBack whose actions they are.
 * Without actions it is a plain row.
 */
@Composable
public fun ActionRow(
    name: String,
    actions: List<RowAction>,
    tag: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    onSwipeToEnd: RowAction? = null,
    role: Role = Role.Button,
    content: @Composable RowScope.() -> Unit,
) {
    val away = actions.firstOrNull { it.destructive }
    if (away == null && onSwipeToEnd == null) {
        ActionRowBody(name, actions, tag, enabled, onClick, role, modifier, content)
        return
    }
    val scope = rememberCoroutineScope()
    // Not saved: a row that comes back would come back swiped away.
    val swipe = remember { SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled) { width -> width / 2 } }
    SwipeToDismissBox(
        state = swipe,
        backgroundContent = {
            // Nothing at rest: its colour would show through the rounded corners of a card.
            when (swipe.dismissDirection) {
                SwipeToDismissBoxValue.StartToEnd -> SwipeBackground(onSwipeToEnd)
                SwipeToDismissBoxValue.EndToStart -> SwipeBackground(away)
                SwipeToDismissBoxValue.Settled -> Unit
            }
        },
        modifier = modifier,
        enableDismissFromStartToEnd = onSwipeToEnd != null,
        enableDismissFromEndToStart = away != null,
        gesturesEnabled = enabled,
        onDismiss = { towards ->
            // It settles again: a removal can fail, and the row that takes its place is drawn in this one.
            scope.launch { swipe.reset() }
            when (towards) {
                SwipeToDismissBoxValue.EndToStart -> away?.onPick?.invoke()
                SwipeToDismissBoxValue.StartToEnd -> onSwipeToEnd?.onPick?.invoke()
                SwipeToDismissBoxValue.Settled -> Unit
            }
        },
    ) {
        ActionRowBody(name, actions, tag, enabled, onClick, role, Modifier, content)
    }
}

@Composable
private fun ActionRowBody(
    name: String,
    actions: List<RowAction>,
    tag: String,
    enabled: Boolean,
    onClick: (() -> Unit)?,
    role: Role,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val hold = if (actions.isEmpty()) null else ({ open = true })
    val touch =
        when {
            onClick != null ->
                Modifier.combinedClickable(
                    enabled = enabled,
                    role = role,
                    onLongClick = hold,
                    onClick = onClick,
                )
            else -> Modifier.semantics(mergeDescendants = true) {}.held(hold.takeIf { enabled })
        }
    val spoken = Modifier.semantics {
        // The menu's rows without opening it, as a swipe is no use to TalkBack.
        if (enabled) customActions = actions.map { it.spoken() } else disabled()
    }
    Row(
        modifier.fillMaxWidth().background(KhepriTheme.colors.surface).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f)
                .then(touch)
                .then(spoken)
                .testTag(tag)
                .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = if (actions.isEmpty()) 16.dp else 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
        if (actions.isNotEmpty()) {
            Box {
                IconButton(onClick = { open = true }, enabled = enabled, modifier = Modifier.testTag("$tag-options")) {
                    Icon(
                        painterResource(R.drawable.ic_more),
                        stringResource(R.string.exercise_options, name),
                        tint = KhepriTheme.colors.mutedForeground,
                    )
                }
                ActionMenu(open, actions, onDismiss = { open = false })
            }
        }
    }
}

private fun RowAction.spoken() =
    CustomAccessibilityAction(label) {
        onPick()
        true
    }

/** Touch and hold on a row without a tap. The button beside it is what TalkBack and a keyboard use. */
@Composable
private fun Modifier.held(onHold: (() -> Unit)?): Modifier {
    if (onHold == null) return this
    val haptics = LocalHapticFeedback.current
    return pointerInput(Unit) {
        detectTapGestures(
            onLongPress = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onHold()
            }
        )
    }
}

@Composable
private fun SwipeBackground(action: RowAction?) {
    if (action == null) return
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxSize()
            .background(if (action.destructive) KhepriTheme.colors.destructive else colors.primary)
            .padding(horizontal = 24.dp),
        horizontalArrangement = if (action.destructive) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            action.label,
            style = MaterialTheme.typography.labelLarge,
            color = if (action.destructive) colors.onError else colors.onPrimary,
        )
    }
}
