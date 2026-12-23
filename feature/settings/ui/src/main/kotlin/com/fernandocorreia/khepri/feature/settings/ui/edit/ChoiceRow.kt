package com.fernandocorreia.khepri.feature.settings.ui.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.feature.settings.ui.R

/**
 * One choice of several in a grouped section (iOS inline `Picker`, and the coaching presets): the [label], an optional
 * [detail] under it, and a tinted check mark when [selected]. Only the mark is tinted, so the row reads as a choice and
 * not a button; TalkBack reads it as a radio button.
 */
@Composable
internal fun ChoiceRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
    enabled: Boolean = true,
) {
    GroupedRow(modifier, onClick = onClick, enabled = enabled, selected = selected) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = KhepriTheme.colors.foreground)
            if (detail != null) {
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = KhepriTheme.colors.mutedForeground)
            }
        }
        if (selected) {
            Icon(
                painterResource(R.drawable.ic_check),
                contentDescription = null,
                tint = KhepriTheme.colors.signal,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
