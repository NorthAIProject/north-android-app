package com.fernandocorreia.khepri.feature.today.ui.myday

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.charts.TrendLineChart
import com.fernandocorreia.khepri.core.charts.TrendPoint
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.ShrinkingText
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.feature.today.domain.model.DayTrend
import com.fernandocorreia.khepri.feature.today.domain.model.DayTrends
import com.fernandocorreia.khepri.feature.today.domain.model.TrendKey
import com.fernandocorreia.khepri.feature.today.domain.model.TrendSample
import java.text.NumberFormat
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * iOS `TrendsSection`: a card per series the server sent, two by two in its order (one column from font scale
 * [ONE_COLUMN_SCALE]), each with its headline number and a line of its readings, then the recent fasts against their
 * targets when there are any.
 */
@Composable
internal fun TrendsSection(trends: DayTrends, zone: ZoneId, modifier: Modifier = Modifier) {
    val spacing = KhepriTheme.spacing.md
    Column(modifier.testTag("trends"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Eyebrow(stringResource(R.string.trends), Modifier.semantics { heading() })
        val columns = if (LocalDensity.current.fontScale >= ONE_COLUMN_SCALE) 1 else 2
        trends.series.chunked(columns).forEach { row ->
            Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(spacing)) {
                row.forEach { TrendCard(it, zone, Modifier.weight(1f).fillMaxHeight()) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (trends.fasts.isNotEmpty()) RecentFasts(trends.fasts, zone)
    }
}

@Composable
private fun TrendCard(trend: DayTrend, zone: ZoneId, modifier: Modifier = Modifier) {
    val color = trendColor(trend.key)
    SurfaceCard(
        modifier.semantics(mergeDescendants = true) {}.testTag("trend-${trendTag(trend.key)}"),
        contentPadding = KhepriTheme.spacing.md,
    ) {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(2.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(trendTitle(trend.key)),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = KhepriTheme.colors.foreground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 6.dp),
            )
            Text(
                trendMeta(trend),
                style = MaterialTheme.typography.labelSmall,
                color = KhepriTheme.colors.mutedForeground,
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(6.dp))
        ShrinkingText(
            withUnit(headline(trend), " ${trend.unit}"),
            MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
        )
        Spacer(Modifier.height(6.dp))
        val resources = LocalResources.current
        TrendLineChart(
            chartPoints(trend.key, trend.points, zone),
            rangeLabel = { low, high -> resources.getString(R.string.range_x_to_y, low, high) },
            modifier = Modifier.fillMaxWidth().height(CHART_HEIGHT),
            unit = trend.unit,
            color = color,
        )
    }
}

/**
 * The chart's points at their own instants, as iOS plots them. Weight and blood pressure are single readings, so two
 * weigh-ins on one day are both drawn; a daily series keeps one point a day (its latest, by the day in [zone]).
 */
internal fun chartPoints(key: TrendKey, samples: List<TrendSample>, zone: ZoneId): List<TrendPoint> {
    val sorted = samples.sortedBy { it.at }
    val kept =
        if (key == TrendKey.Weight || key == TrendKey.Systolic) {
            sorted
        } else {
            sorted.associateBy { it.at.atZone(zone).toLocalDate() }.values.toList()
        }
    return kept.map { TrendPoint(it.at, it.value) }
}

/** Weight and sleep with one decimal, the others whole, grouped in the app's language. */
@Composable
private fun headline(trend: DayTrend): String {
    val decimals = if (trend.key == TrendKey.Weight || trend.key == TrendKey.Sleep) 1 else 0
    return NumberFormat.getNumberInstance(appLocale())
        .apply {
            minimumFractionDigits = decimals
            maximumFractionDigits = decimals
        }
        .format(trend.headline)
}

@Composable
private fun trendMeta(trend: DayTrend): String =
    when (trend.key) {
        TrendKey.Weight,
        TrendKey.Systolic -> stringResource(R.string.x_readings, trend.count)
        else -> stringResource(R.string.x_days, trend.windowDays)
    }

private fun trendTitle(key: TrendKey): Int =
    when (key) {
        TrendKey.Weight -> R.string.weight
        TrendKey.Systolic -> R.string.systolic
        TrendKey.ActiveEnergy -> R.string.energy
        TrendKey.Sleep -> R.string.sleep
        TrendKey.Caffeine -> R.string.caffeine
    }

private fun trendTag(key: TrendKey): String =
    when (key) {
        TrendKey.Weight -> "weight"
        TrendKey.Systolic -> "systolic"
        TrendKey.ActiveEnergy -> "active-energy"
        TrendKey.Sleep -> "sleep"
        TrendKey.Caffeine -> "caffeine"
    }

@Composable
private fun trendColor(key: TrendKey): Color =
    when (key) {
        TrendKey.Weight -> KhepriTheme.colors.dayStand
        TrendKey.Systolic -> KhepriTheme.colors.dayMove
        TrendKey.ActiveEnergy -> KhepriTheme.colors.dayExercise
        TrendKey.Sleep -> KhepriTheme.colors.daySleep
        TrendKey.Caffeine -> KhepriTheme.colors.dayCaffeine
    }

private const val ONE_COLUMN_SCALE = 1.5f
private val CHART_HEIGHT = 36.dp

@Preview
@Composable
private fun TrendsSectionPreview() {
    KhepriTheme { Column { TrendsSection(previewTrends(), ZoneOffset.UTC) } }
}
