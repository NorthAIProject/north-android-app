package com.fernandocorreia.khepri.feature.coach.ui.memories

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.coach.domain.model.Memory
import com.fernandocorreia.khepri.feature.coach.domain.model.MemoryUse
import com.fernandocorreia.khepri.feature.coach.ui.R as CoachR
import com.fernandocorreia.khepri.feature.coach.ui.list.DeleteBackground

private const val BUSY_ALPHA = 0.5f

/** A memory's words, its category and, when it is not the default, how the coach uses it. */
@Composable
internal fun MemoryText(memory: Memory, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            memory.content,
            style = MaterialTheme.typography.bodyLarge,
            color =
                if (memory.use == MemoryUse.Never) KhepriTheme.colors.mutedForeground
                else KhepriTheme.colors.foreground,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                categoryLabel(memory.category),
                style = MaterialTheme.typography.bodySmall,
                color = KhepriTheme.colors.mutedForeground,
            )
            when (memory.use) {
                MemoryUse.Always ->
                    UseNote(CoachR.drawable.ic_pin, stringResource(R.string.always_used), KhepriTheme.colors.signal)
                MemoryUse.Never ->
                    UseNote(
                        CoachR.drawable.ic_visibility_off,
                        stringResource(R.string.not_used),
                        KhepriTheme.colors.mutedForeground,
                    )
                MemoryUse.WhenRelevant -> Unit
            }
        }
    }
}

@Composable
private fun UseNote(icon: Int, text: String, color: androidx.compose.ui.graphics.Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = color)
    }
}

/** A memory the coach proposed: Keep or Discard, nothing else. */
@Composable
internal fun PendingMemory(
    memory: Memory,
    busy: Boolean,
    onKeep: () -> Unit,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxWidth().padding(16.dp).testTag("pending-memory"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MemoryText(memory, Modifier.semantics(mergeDescendants = true) {})
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            ProminentButton(
                stringResource(R.string.keep),
                onClick = onKeep,
                loading = busy,
                modifier = Modifier.weight(1f).testTag("memory-keep"),
            )
            OutlinedButton(
                onClick = onDiscard,
                enabled = !busy,
                shape = RoundedCornerShape(KhepriTheme.radii.control),
                modifier = Modifier.weight(1f).testTag("memory-discard"),
            ) {
                Text(stringResource(R.string.discard))
            }
        }
    }
}

/**
 * A memory the coach keeps. Touch and hold for its menu (when the coach uses it, Edit, Forget), as iOS's context menu;
 * a swipe towards the start forgets it. TalkBack offers the same as actions.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun RememberedMemory(
    memory: Memory,
    busy: Boolean,
    onUse: (MemoryUse) -> Unit,
    onEdit: () -> Unit,
    onForget: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menu by rememberSaveable(memory.id) { mutableStateOf(false) }
    // Not saved: a row that comes back would come back swiped away.
    val swipe = remember { SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled) { width -> width / 2 } }
    val offered = rowActions(memory.use, onUse, onEdit, onForget)
    val actions = if (busy) emptyList() else offered
    val menuLabel = stringResource(R.string.use)
    SwipeToDismissBox(
        state = swipe,
        backgroundContent = { DeleteBackground() },
        modifier = modifier.clip(RoundedCornerShape(KhepriTheme.radii.medium)),
        enableDismissFromStartToEnd = false,
        gesturesEnabled = !busy,
        onDismiss = { if (it == SwipeToDismissBoxValue.EndToStart) onForget() },
    ) {
        Box {
            MemoryText(
                memory,
                Modifier.fillMaxWidth()
                    .background(KhepriTheme.colors.surface)
                    .combinedClickable(
                        enabled = !busy,
                        onClickLabel = menuLabel,
                        onLongClickLabel = menuLabel,
                        onLongClick = { menu = true },
                        onClick = { menu = true },
                    )
                    .semantics(mergeDescendants = true) { customActions = actions }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .alpha(if (busy) BUSY_ALPHA else 1f)
                    .testTag("remembered-memory"),
            )
            RowMenu(menu, memory.use, onDismiss = { menu = false }, onUse, onEdit, onForget)
        }
    }
}

@Composable
private fun rowActions(
    current: MemoryUse,
    onUse: (MemoryUse) -> Unit,
    onEdit: () -> Unit,
    onForget: () -> Unit,
): List<CustomAccessibilityAction> {
    val uses = MemoryUse.entries.filter { it != current }.map { it to useLabel(it) }
    val edit = stringResource(R.string.edit)
    val forget = stringResource(R.string.forget)
    return uses.map { (use, label) -> CustomAccessibilityAction(label) { onUse(use).let { true } } } +
        CustomAccessibilityAction(edit) { onEdit().let { true } } +
        CustomAccessibilityAction(forget) { onForget().let { true } }
}

@Composable
private fun RowMenu(
    open: Boolean,
    current: MemoryUse,
    onDismiss: () -> Unit,
    onUse: (MemoryUse) -> Unit,
    onEdit: () -> Unit,
    onForget: () -> Unit,
) {
    DropdownMenu(
        expanded = open,
        onDismissRequest = onDismiss,
        // Its own window: Maestro finds the items by id only with this.
        modifier = Modifier.semantics { testTagsAsResourceId = true },
    ) {
        Text(
            stringResource(R.string.use),
            style = MaterialTheme.typography.labelMedium,
            color = KhepriTheme.colors.mutedForeground,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        MemoryUse.entries.forEach { use ->
            DropdownMenuItem(
                text = { Text(useLabel(use)) },
                onClick = {
                    onDismiss()
                    if (use != current) onUse(use)
                },
                leadingIcon = { RadioButton(selected = use == current, onClick = null) },
                modifier =
                    Modifier.semantics {
                            selected = use == current
                            role = Role.RadioButton
                        }
                        .testTag("memory-use-${use.name.lowercase()}"),
            )
        }
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text(stringResource(R.string.edit)) },
            onClick = {
                onDismiss()
                onEdit()
            },
            modifier = Modifier.testTag("memory-edit"),
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.forget), color = KhepriTheme.colors.destructive) },
            onClick = {
                onDismiss()
                onForget()
            },
            leadingIcon = {
                Icon(painterResource(CoachR.drawable.ic_delete), null, tint = KhepriTheme.colors.destructive)
            },
            modifier = Modifier.testTag("memory-forget"),
        )
    }
}
