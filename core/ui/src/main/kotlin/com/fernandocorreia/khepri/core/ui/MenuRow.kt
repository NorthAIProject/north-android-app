package com.fernandocorreia.khepri.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics

/**
 * iOS `Picker` in a form (`HourPicker`, the stats digest): the [label] and the chosen [value], read by TalkBack as a
 * drop-down list; a tap opens a menu of [options] (grouped by [groupOf]) anchored at the value's end, scrolled to the
 * chosen one, which is marked. A row not [enabled] is muted and opens nothing. [open] and the choice live in the page's
 * state.
 */
@Composable
public fun <T> MenuRow(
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
    icon: Painter? = null,
    enabled: Boolean = true,
    groupOf: (T) -> String? = { null },
) {
    Box(modifier) {
        NavigationRow(
            label,
            onClick = onOpen,
            value = value,
            icon = icon,
            chevron = false,
            enabled = enabled,
            modifier = Modifier.semantics { role = Role.DropdownList }.testTag(tag),
        )
        Box(Modifier.align(Alignment.TopEnd)) {
            ChoiceMenu(open, options, chosen, onDismiss, onPick, tag, groupOf = groupOf)
        }
    }
}
