package com.fernandocorreia.khepri.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow

/**
 * One choice of several in a menu's own window, at most [MENU_MAX_HEIGHT] tall and opened at the [chosen] one. Options
 * that follow each other with the same [groupOf] stand under its name. Its tags are readable by Maestro.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
public fun <T> ChoiceMenu(
    open: Boolean,
    options: List<Pair<T, String>>,
    chosen: T?,
    onDismiss: () -> Unit,
    onPick: (T) -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    groupOf: (T) -> String? = { null },
) {
    DropdownMenu(
        expanded = open,
        onDismissRequest = onDismiss,
        modifier = modifier.heightIn(max = MENU_MAX_HEIGHT).semantics { testTagsAsResourceId = true },
    ) {
        Column(Modifier.selectableGroup()) {
            options.forEachIndexed { index, (option, text) ->
                val group = groupOf(option)
                if (group != null && group != options.getOrNull(index - 1)?.let { groupOf(it.first) }) {
                    Eyebrow(group, Modifier.padding(horizontal = 12.dp, vertical = 8.dp).semantics { heading() })
                }
                Choice(text, option == chosen, { onPick(option) }, "$tag-$index")
            }
        }
    }
}

@Composable
private fun Choice(text: String, chosen: Boolean, onClick: () -> Unit, tag: String) {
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
