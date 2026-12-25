package com.fernandocorreia.khepri.feature.progress.ui.horizon

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.core.ui.oneDecimal
import com.fernandocorreia.khepri.feature.progress.domain.model.Forecast
import com.fernandocorreia.khepri.feature.progress.domain.model.ForecastOf
import com.fernandocorreia.khepri.feature.progress.domain.model.RangeBar
import com.fernandocorreia.khepri.feature.progress.ui.components.LinkRow
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText
import com.fernandocorreia.khepri.feature.progress.ui.components.TABULAR

/** One number on the day looked at: its range in words and on a track. A lift opens its own page. */
@Composable
internal fun ForecastRow(
    forecast: Forecast,
    offsetDays: Int,
    onEvent: (HorizonEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lift = forecast.of as? ForecastOf.Lift
    val hint = stringResource(R.string.shows_this_lifts_history_and_forecast)
    LinkRow(
        onClick = lift?.let { { onEvent(HorizonEvent.OpenLift(it)) } },
        modifier =
            modifier
                .semantics { if (lift != null) onClick(hint, null) }
                .testTag("horizon-forecast-${lift?.key ?: forecast.of.tag}"),
    ) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
            Heading(forecast, offsetDays)
            Range(forecast, offsetDays)
            forecast.trackRecord?.let { QuietText(it) }
            forecast.footnote?.let { QuietText(it) }
        }
    }
}

@Composable
private fun Heading(forecast: Forecast, offsetDays: Int) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier, Arrangement.spacedBy(KhepriTheme.spacing.sm), Alignment.CenterVertically) {
            Text(
                forecast.of.name(),
                Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            forecast.note?.let { QuietText(it) }
        }
        rangeText(forecast, offsetDays)?.let { range ->
            Row(Modifier, Arrangement.spacedBy(KhepriTheme.spacing.sm), Alignment.CenterVertically) {
                if (forecast.of is ForecastOf.Lift) QuietText(stringResource(R.string.est_1rm_2))
                Text(range, style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = TABULAR))
            }
        }
    }
}

@Composable
private fun Range(forecast: Forecast, offsetDays: Int) {
    val bar = forecast.bar(offsetDays)
    when {
        !forecast.isReady -> forecast.needs.forEach { QuietText(it) }
        bar != null -> Track(bar, isToday = offsetDays == 0)
        else -> QuietText(stringResource(R.string.forecast_only_x_weeks_out_so_far_it, forecast.reach / DAYS_A_WEEK))
    }
}

/**
 * The range as a bar with a notch at its middle, never a dot, and a thin mark where today's level is to measure it
 * against. Today's own range has no width: a bar is never shorter than it is thick, and one that short has no notch.
 */
@Composable
private fun Track(bar: RangeBar, isToday: Boolean, modifier: Modifier = Modifier) {
    val low by animateFloatAsState(bar.low.toFloat())
    val mid by animateFloatAsState(bar.mid.toFloat())
    val high by animateFloatAsState(bar.high.toFloat())
    val colors = KhepriTheme.colors
    Canvas(modifier.fillMaxWidth().height(TRACK_HEIGHT)) {
        val thick = BAR_HEIGHT.toPx()
        val top = center.y - thick / 2
        val now = size.width * bar.now.toFloat()
        drawLine(colors.border, Offset(0f, center.y), Offset(size.width, center.y), 1.dp.toPx())
        drawLine(colors.mutedForeground, Offset(now, 0f), Offset(now, size.height), 1.dp.toPx())
        val width = size.width * (high - low)
        val hasRoom = width > thick
        drawRoundRect(
            colors.foreground,
            Offset(if (hasRoom) size.width * low else size.width * mid - thick / 2, top),
            Size(width.coerceAtLeast(thick), thick),
            CornerRadius(thick / 2),
        )
        if (!isToday && hasRoom) {
            val notch = NOTCH_WIDTH.toPx()
            drawRect(colors.card, Offset(size.width * mid - notch / 2, top), Size(notch, thick))
        }
    }
}

@Composable
private fun rangeText(forecast: Forecast, offsetDays: Int): String? {
    val point = forecast.point(offsetDays)
    if (!forecast.isReady || point == null) return null
    val number = if (offsetDays == 0) oneDecimal(point.mid) else "${oneDecimal(point.low)}–${oneDecimal(point.high)}"
    return "$number ${forecast.unit}"
}

@Composable
private fun ForecastOf.name(): String =
    when (this) {
        is ForecastOf.Lift -> name
        ForecastOf.BodyWeight -> stringResource(R.string.body_weight)
        ForecastOf.Waist -> stringResource(R.string.waist)
    }

private val ForecastOf.tag: String
    get() = if (this == ForecastOf.Waist) "waist" else "weight"

private val TRACK_HEIGHT = 12.dp
private val BAR_HEIGHT = 8.dp
private val NOTCH_WIDTH = 2.dp
