package com.fernandocorreia.khepri.feature.today.ui.components

import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R

/** The title and Done of a sheet that saves as it goes, so there is nothing to cancel. */
@Composable
internal fun DoneHeader(
    title: String,
    onDone: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(
        modifier.fillMaxWidth().padding(start = KhepriTheme.spacing.lg, end = KhepriTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        TextButton(onClick = onDone, enabled = enabled, modifier = Modifier.testTag(tag)) {
            Text(stringResource(R.string.done), fontWeight = FontWeight.SemiBold)
        }
    }
}

@Preview
@Composable
private fun DoneHeaderPreview() {
    KhepriTheme { DoneHeader(stringResource(R.string.notifications), onDone = {}, tag = "preview") }
}
