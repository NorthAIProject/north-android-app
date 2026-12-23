package com.fernandocorreia.khepri.feature.nutrition.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.isLargeText

/**
 * iOS `LabeledContent`: [label] with an optional [detail] under it, and [value] at the end, or under them when text is
 * large.
 */
@Composable
internal fun RowScope.LabeledValue(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
) {
    val quiet = KhepriTheme.colors.mutedForeground
    Column(modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = quiet)
        if (isLargeText()) Text(value, style = MaterialTheme.typography.bodyMedium, color = quiet)
    }
    if (!isLargeText()) Text(value, style = MaterialTheme.typography.bodyMedium, color = quiet)
}
