package com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.wellbeing.ui.R as WellbeingR

/** The ways to add to the library, and to have it read again. One file goes up at a time. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun KnowledgeMenu(
    queued: Boolean,
    uploading: Boolean,
    onEvent: (KnowledgeEvent) -> Unit,
    onAddFile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    val pick = { action: () -> Unit ->
        open = false
        action()
    }
    Box(modifier) {
        IconButton(onClick = { open = true }, modifier = Modifier.testTag("knowledge-add")) {
            Icon(painterResource(R.drawable.ic_add), stringResource(R.string.add))
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            // Its own window: Maestro finds the items by id only with this.
            modifier = Modifier.semantics { testTagsAsResourceId = true },
        ) {
            Item(stringResource(R.string.write_a_note), R.drawable.ic_edit, "menu-write-note") {
                pick { onEvent(KnowledgeEvent.WriteNote) }
            }
            Item(stringResource(R.string.add_a_file), R.drawable.ic_document, "menu-add-file", !uploading) {
                pick(onAddFile)
            }
            HorizontalDivider(color = KhepriTheme.colors.border)
            Item(
                stringResource(if (queued) R.string.queued_to_read_again else R.string.re_read_everything),
                WellbeingR.drawable.ic_refresh,
                "menu-read-again",
                enabled = !queued,
            ) {
                pick { onEvent(KnowledgeEvent.ReadAllAgain) }
            }
        }
    }
}

@Composable
private fun Item(label: String, @DrawableRes icon: Int, tag: String, enabled: Boolean = true, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label, style = MaterialTheme.typography.bodyLarge) },
        onClick = onClick,
        leadingIcon = { Icon(painterResource(icon), contentDescription = null) },
        enabled = enabled,
        modifier = Modifier.testTag(tag),
    )
}

@Preview
@Composable
private fun KnowledgeMenuPreview() {
    KhepriTheme { KnowledgeMenu(queued = false, uploading = false, onEvent = {}, onAddFile = {}) }
}
