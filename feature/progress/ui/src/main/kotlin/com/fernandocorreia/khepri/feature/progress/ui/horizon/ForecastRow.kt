package com.fernandocorreia.khepri.feature.progress.ui.horizon

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.core.ui.oneDecimal
import com.fernandocorreia.khepri.feature.progress.domain.model.Forecast
import com.fernandocorreia.khepri.feature.progress.domain.model.ForecastOf
import com.fernandocorreia.khepri.feature.progress.domain.model.ForecastPoint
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
    val hint = stringResource(R.string.show_this_lifts_history_and_forecast)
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

/** The range has a line of its own: it grows with the day, and beside the name it would move the rows under it. */
@Composable
private fun Heading(forecast: Forecast, offsetDays: Int) {
    val spacing = Arrangement.spacedBy(KhepriTheme.spacing.sm)
    val point = forecast.point(offsetDays).takeIf { forecast.isReady }
    Column(verticalArrangement = spacing) {
        Row(Modifier, spacing, Alignment.CenterVertically) {
            Text(
                forecast.of.name(),
                Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            forecast.note?.let { QuietText(it) }
        }
        if (point != null) {
            Row(Modifier, spacing, Alignment.CenterVertically) {
                if (forecast.of is ForecastOf.Lift) QuietText(stringResource(R.string.est_1rm_2))
                if (offsetDays == 0) Number("${oneDecimal(point.mid)} ${forecast.unit}")
                else ExpectedRange(point, forecast.unit)
            }
        }
    }
}

/**
 * "139.4–142.2 kg"; one number when both ends read the same, as the first days' can. TalkBack gets it in words, as text
 * and not a description: a description can be read in place of the rest of the row.
 */
@Composable
private fun ExpectedRange(point: ForecastPoint, unit: String) {
    val low = oneDecimal(point.low)
    val high = oneDecimal(point.high)
    val spoken = stringResource(R.string.x_to_x_x, low, high, unit)
    if (low == high) Number("$low $unit")
    else Number("$low–$high $unit", Modifier.clearAndSetSemantics { text = AnnotatedString(spoken) })
}

@Composable
private fun Number(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = TABULAR))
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
