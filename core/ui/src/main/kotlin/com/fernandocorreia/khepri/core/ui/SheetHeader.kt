package com.fernandocorreia.khepri.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * Cancel ([cancel] says so in another word), the title, and what confirms the sheet when it has something to confirm.
 * Large text leaves no room for the title between them, so it goes under. [saysTitle] is for a sheet whose title
 * changes while it is open: TalkBack says the new one.
 */
@Composable
public fun SheetHeader(
    title: String,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    canCancel: Boolean = true,
    cancel: String = stringResource(R.string.cancel),
    saysTitle: Boolean = false,
    confirm: (@Composable () -> Unit)? = null,
) {
    val isUnder = isLargeText()
    Column(modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onCancel, enabled = canCancel, modifier = Modifier.testTag("sheet-cancel")) {
                Text(cancel)
            }
            if (isUnder) Spacer(Modifier.weight(1f))
            else
                Title(title, if (confirm == null) TextAlign.Start else TextAlign.Center, saysTitle, Modifier.weight(1f))
            confirm?.invoke()
        }
        if (isUnder) Title(title, TextAlign.Start, saysTitle, Modifier.fillMaxWidth())
    }
}

@Composable
private fun Title(title: String, align: TextAlign, isSaid: Boolean, modifier: Modifier = Modifier) {
    Text(
        title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        textAlign = align,
        modifier =
            modifier.padding(horizontal = 8.dp).semantics {
                heading()
                if (isSaid) liveRegion = LiveRegionMode.Polite
            },
    )
}

@Composable
public fun SaveButton(
    onSave: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    label: String = stringResource(R.string.save),
) {
    TextButton(onClick = onSave, enabled = enabled, modifier = modifier.testTag("sheet-save")) {
        Text(label, fontWeight = FontWeight.SemiBold)
    }
}
