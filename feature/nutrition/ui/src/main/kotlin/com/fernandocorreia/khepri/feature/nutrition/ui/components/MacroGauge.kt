package com.fernandocorreia.khepri.feature.nutrition.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme

/** How much of [target] is taken, never past its end. Silent: the numbers beside it say it. */
@Composable
internal fun MacroGauge(amount: Double, target: Double, color: Color, modifier: Modifier = Modifier) {
    LinearProgressIndicator(
        progress = { (amount / target.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f) },
        color = color,
        trackColor = KhepriTheme.colors.muted,
        gapSize = 0.dp,
        drawStopIndicator = {},
        modifier = modifier.fillMaxWidth().clearAndSetSemantics {},
    )
}

@Preview
@Composable
private fun MacroGaugePreview() {
    KhepriTheme { MacroGauge(120.0, 260.0, KhepriTheme.colors.signal) }
}
