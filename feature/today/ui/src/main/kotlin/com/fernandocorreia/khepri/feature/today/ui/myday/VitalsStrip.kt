package com.fernandocorreia.khepri.feature.today.ui.myday

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.today.domain.model.Vitals

/**
 * iOS `VitalsStrip`, Phase 2 subset: energy, daylight and screen time, each a gauge over its value. Draws nothing when
 * the server sent none of them.
 */
@Composable
internal fun VitalsStrip(vitals: Vitals, modifier: Modifier = Modifier) {
    if (!vitals.hasAny()) return
    val gauges = vitalGauges(vitals)
    val colors = KhepriTheme.colors
    Row(
        modifier.height(IntrinsicSize.Max).testTag("vitals-strip"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val tile = Modifier.weight(1f).fillMaxHeight()
        VitalTile(
            label = stringResource(R.string.energy),
            value = vitals.energyPercent?.toString(),
            unit = "%",
            fraction = gauges.energy,
            color = colors.dayMove,
            modifier = tile,
        )
        VitalTile(
            label = stringResource(R.string.sunlight),
            value = vitals.daylightMinutes?.toString(),
            unit = stringResource(R.string.min_2),
            fraction = gauges.daylight,
            color = colors.daySun,
            modifier = tile,
        )
        VitalTile(
            label = stringResource(R.string.screen),
            value = vitals.screenMinutes?.let { durationText(it) },
            unit = "",
            fraction = gauges.screen,
            color = colors.dayScreen,
            modifier = tile,
        )
    }
}

@Composable
private fun VitalTile(
    label: String,
    value: String?,
    unit: String,
    fraction: Double,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .background(KhepriTheme.colors.card, RoundedCornerShape(KhepriTheme.radii.medium))
            .semantics(mergeDescendants = true) {}
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ArcGauge(if (value == null) 0.0 else fraction, color, lineWidth = 4.dp, modifier = Modifier.size(34.dp))
        val style = MaterialTheme.typography.titleSmall
        val shown = if (value == null) NO_VALUE else if (unit.isEmpty()) value else "$value $unit"
        ShrinkingText(shown, style, color = KhepriTheme.colors.cardForeground)
        ShrinkingText(
            label,
            MaterialTheme.typography.labelSmall,
            color = KhepriTheme.colors.mutedForeground,
            fontWeight = null,
        )
    }
}

@Preview
@Composable
private fun VitalsStripPreview() {
    KhepriTheme { VitalsStrip(Vitals(energyPercent = 32, daylightMinutes = 84, screenMinutes = null)) }
}
