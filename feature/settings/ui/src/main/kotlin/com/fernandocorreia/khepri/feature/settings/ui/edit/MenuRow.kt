package com.fernandocorreia.khepri.feature.settings.ui.edit

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.ui.NavigationRow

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
    icon: Painter? = null,
) {
    Box(modifier) {
        NavigationRow(
            label,
            onClick = onOpen,
            value = value,
            icon = icon,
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

private val MENU_MAX_HEIGHT = 336.dp
