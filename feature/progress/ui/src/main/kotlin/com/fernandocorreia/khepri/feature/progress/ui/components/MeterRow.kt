package com.fernandocorreia.khepri.feature.progress.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.copy

/** A name and its number over a bar filled to [fraction] of the row. */
@Composable
internal fun MeterRow(
    label: String,
    value: String,
    fraction: Double,
    modifier: Modifier = Modifier,
    color: Color = KhepriTheme.colors.signal,
    valueColor: Color = KhepriTheme.colors.mutedForeground,
) {
    GroupedRow(modifier) { Meter(label, value, fraction, Modifier.weight(1f), color, valueColor) }
}

/** [MeterRow] for a row that holds more than the bar. */
@Composable
internal fun Meter(
    label: String,
    value: String,
    fraction: Double?,
    modifier: Modifier = Modifier,
    color: Color = KhepriTheme.colors.signal,
    valueColor: Color = KhepriTheme.colors.mutedForeground,
) {
    Column(modifier, Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            BodyText(label)
            Text(
                value,
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = TABULAR),
                color = valueColor,
            )
        }
        if (fraction != null) MeterBar(fraction, color = color)
    }
}

/** A bar filled to [fraction] of its width. */
@Composable
internal fun MeterBar(fraction: Double, modifier: Modifier = Modifier, color: Color = KhepriTheme.colors.signal) {
    Box(modifier.fillMaxWidth().height(BAR_HEIGHT).clip(CircleShape).background(KhepriTheme.colors.muted)) {
        Box(
            Modifier.fillMaxWidth(fraction.toFloat().coerceIn(0f, 1f)).height(BAR_HEIGHT).background(color, CircleShape)
        )
    }
}

private val BAR_HEIGHT = 5.dp
