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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.ShrinkingText
import com.fernandocorreia.khepri.core.ui.durationText
import com.fernandocorreia.khepri.feature.today.domain.model.Day

/**
 * iOS `VitalsStrip`: five gauges, always shown. Caffeine, energy, sunlight and screen time, then the first milestone
 * tracker or, without one, the streak. A vital the server did not send shows [NO_VALUE] over an empty gauge.
 */
@Composable
internal fun VitalsStrip(day: Day, modifier: Modifier = Modifier) {
    val gauges = vitalGauges(day.vitals)
    val colors = KhepriTheme.colors
    val vitals = day.vitals
    Row(
        modifier.height(IntrinsicSize.Max).testTag("vitals-strip"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val tile = Modifier.weight(1f).fillMaxHeight()
        VitalTile(
            stringResource(R.string.caffeine),
            day.caffeine.activeMg.toString(),
            stringResource(R.string.mg),
            caffeineFraction(day.caffeine),
            colors.dayCaffeine,
            tile,
        )
        VitalTile(
            stringResource(R.string.energy),
            vitals.energyPercent?.toString(),
            "%",
            gauges.energy,
            colors.dayMove,
            tile,
        )
        VitalTile(
            stringResource(R.string.sunlight),
            vitals.daylightMinutes?.toString(),
            stringResource(R.string.min_2),
            gauges.daylight,
            colors.daySun,
            tile,
        )
        VitalTile(
            stringResource(R.string.screen),
            vitals.screenMinutes?.let { durationText(it) },
            "",
            gauges.screen,
            colors.dayScreen,
            tile,
        )
        val tracker = day.milestones.firstOrNull()
        if (tracker != null) {
            VitalTile(
                tracker.name,
                tracker.monthsSince.toString(),
                stringResource(R.string.mo),
                tracker.fraction,
                if (tracker.due) colors.dayMove else colors.dayStand,
                tile,
            )
        } else {
            VitalTile(
                stringResource(R.string.streak),
                day.streak.toString(),
                stringResource(R.string.d),
                streakFraction(day.streak),
                colors.ember,
                tile,
            )
        }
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
        ShrinkingText(
            vitalValue(value, unit),
            MaterialTheme.typography.titleSmall,
            color = KhepriTheme.colors.cardForeground,
            minShrink = VALUE_MIN_SHRINK,
        )
        ShrinkingText(
            label,
            MaterialTheme.typography.labelSmall,
            color = KhepriTheme.colors.mutedForeground,
            fontWeight = null,
        )
    }
}

/** "72 mg": the value, then its unit smaller and quiet, sized relative to the value so both shrink together. */
@Composable
private fun vitalValue(value: String?, unit: String): AnnotatedString =
    if (value == null) {
        AnnotatedString(NO_VALUE)
    } else {
        buildAnnotatedString {
            append(value)
            if (unit.isNotEmpty()) {
                val quiet =
                    SpanStyle(
                        color = KhepriTheme.colors.mutedForeground,
                        fontSize = UNIT_SIZE.em,
                        fontWeight = FontWeight.Normal,
                    )
                withStyle(quiet) { append(" $unit") }
            }
        }
    }

private const val UNIT_SIZE = 0.8f
private const val VALUE_MIN_SHRINK = 0.45f

@Preview
@Composable
private fun VitalsStripPreview() {
    KhepriTheme { VitalsStrip(previewDay()) }
}
