package com.fernandocorreia.khepri.feature.nutrition.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme

/** One thing that can be done to a row. A [destructive] one is red. */
internal data class RowAction(
    val label: String,
    @param:DrawableRes val icon: Int?,
    val tag: String,
    val destructive: Boolean = false,
    val onPick: () -> Unit,
)

/** [actions] in a menu's own window, whose tags Maestro can read. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun ActionMenu(
    open: Boolean,
    actions: List<RowAction>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DropdownMenu(
        expanded = open,
        onDismissRequest = onDismiss,
        modifier = modifier.semantics { testTagsAsResourceId = true },
    ) {
        actions.forEach { action ->
            val color = if (action.destructive) KhepriTheme.colors.destructive else KhepriTheme.colors.foreground
            DropdownMenuItem(
                text = { Text(action.label, color = color, style = MaterialTheme.typography.bodyLarge) },
                onClick = {
                    onDismiss()
                    action.onPick()
                },
                leadingIcon =
                    action.icon?.let { { Icon(painterResource(it), contentDescription = null, tint = color) } },
                modifier = Modifier.testTag(action.tag),
            )
        }
    }
}
