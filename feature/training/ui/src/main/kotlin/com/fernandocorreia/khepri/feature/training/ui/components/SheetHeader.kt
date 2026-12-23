package com.fernandocorreia.khepri.feature.training.ui.components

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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.isLargeText

/**
 * Cancel, the title, and what confirms the sheet when it has something to confirm. Large text leaves no room for the
 * title between them, so it goes under.
 */
@Composable
internal fun SheetHeader(
    title: String,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    canCancel: Boolean = true,
    confirm: (@Composable () -> Unit)? = null,
) {
    val isUnder = isLargeText()
    Column(modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onCancel, enabled = canCancel, modifier = Modifier.testTag("sheet-cancel")) {
                Text(stringResource(R.string.cancel))
            }
            if (isUnder) Spacer(Modifier.weight(1f))
            else Title(title, if (confirm == null) TextAlign.Start else TextAlign.Center, Modifier.weight(1f))
            confirm?.invoke()
        }
        if (isUnder) Title(title, TextAlign.Start, Modifier.fillMaxWidth())
    }
}

@Composable
private fun Title(title: String, align: TextAlign, modifier: Modifier = Modifier) {
    Text(
        title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        textAlign = align,
        modifier = modifier.padding(horizontal = 8.dp).semantics { heading() },
    )
}

@Composable
internal fun SaveButton(
    onSave: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    label: String = stringResource(R.string.save),
) {
    TextButton(onClick = onSave, enabled = enabled, modifier = modifier.testTag("sheet-save")) {
        Text(label, fontWeight = FontWeight.SemiBold)
    }
}
