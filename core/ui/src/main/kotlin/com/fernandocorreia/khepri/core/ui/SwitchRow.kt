package com.fernandocorreia.khepri.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme

/**
 * iOS `Toggle` in a form: an optional [icon] (a `Label`'s), the [label] with an optional [detail] and [note] under it,
 * and a switch. The whole row toggles it, unless it is not [enabled].
 */
@Composable
public fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
    enabled: Boolean = true,
    icon: Painter? = null,
    note: (@Composable () -> Unit)? = null,
) {
    GroupedRow(modifier.toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = KhepriTheme.colors.signal, modifier = Modifier.size(24.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                label,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) KhepriTheme.colors.foreground else KhepriTheme.colors.mutedForeground,
            )
            if (!detail.isNullOrEmpty()) {
                Text(detail, style = MaterialTheme.typography.bodySmall, color = KhepriTheme.colors.mutedForeground)
            }
            note?.invoke()
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors =
                SwitchDefaults.colors(
                    checkedTrackColor = KhepriTheme.colors.signal,
                    checkedThumbColor = KhepriTheme.colors.primaryForeground,
                    uncheckedTrackColor = KhepriTheme.colors.muted,
                    uncheckedBorderColor = KhepriTheme.colors.border,
                ),
        )
    }
}
