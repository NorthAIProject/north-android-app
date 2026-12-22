package com.fernandocorreia.khepri.feature.progress.ui.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.charts.DatedValue
import com.fernandocorreia.khepri.core.charts.MarkedLineChart
import com.fernandocorreia.khepri.core.charts.MarkedPoint
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.dayAndMonth
import com.fernandocorreia.khepri.core.ui.upToOneDecimal
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyStats
import com.fernandocorreia.khepri.feature.progress.domain.model.Girth
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.domain.model.WeightTrend
import com.fernandocorreia.khepri.feature.progress.ui.components.BlockContent
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.ChartKeys
import com.fernandocorreia.khepri.feature.progress.ui.components.KeyMark
import com.fernandocorreia.khepri.feature.progress.ui.components.MissingData
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText
import com.fernandocorreia.khepri.feature.progress.ui.components.StatsSection
import com.fernandocorreia.khepri.feature.progress.ui.components.TABULAR
import com.fernandocorreia.khepri.feature.progress.ui.components.length
import com.fernandocorreia.khepri.feature.progress.ui.components.lengthText
import com.fernandocorreia.khepri.feature.progress.ui.components.lengthUnit
import com.fernandocorreia.khepri.feature.progress.ui.components.weight
import com.fernandocorreia.khepri.feature.progress.ui.components.weightUnit
import java.util.Locale

/** iOS `BodyTrendSections`, which sit on its Body page; Android has none, so they close Training Stats. */
@Composable
internal fun BodySections(
    state: TrainingStatsUiState,
    onEvent: (TrainingStatsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val body = state.body.value
    Column(modifier, verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xl)) {
        StatsSection(
            stringResource(R.string.weight_trend),
            Modifier.testTag("stats-weight"),
            notes = if (body == null) emptyList() else listOf(stringResource(R.string.stats_body_window)),
        ) {
            BlockContent(state.body, "stats-body", onRetry = { onEvent(TrainingStatsEvent.Retry(StatsPart.Body)) }) {
                Weight(it.weight, it.units)
            }
        }
        if (body != null && body.measurements.isNotEmpty()) Measurements(body)
    }
}

@Composable
private fun Weight(weight: WeightTrend, units: StatsUnits) {
    if (weight.state.isShort) {
        MissingData(weight.needs, weight.read)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
        BodyText(weight.read)
        // The state looks at the last two weeks, so the window can hold too few points to draw all the same.
        if (weight.trend.size > 1) {
            val locale = appLocale()
            Column {
                QuietText(units.weightUnit())
                MarkedLineChart(
                    weight.trend.map { MarkedPoint(it.date, units.weight(it.kg)) },
                    description = sentences(listOf(stringResource(R.string.body_weight_by_day), weight.read)),
                    dateLabel = { dayAndMonth(it, locale) },
                    valueLabel = { upToOneDecimal(it, locale) },
                    modifier = Modifier.fillMaxWidth().height(200.dp),
                    rawPoints = weight.raw.map { DatedValue(it.date, units.weight(it.kg)) },
                )
            }
            ChartKeys(
                listOf(
                    KeyMark.TrendLine to stringResource(R.string.trend),
                    KeyMark.FaintDot to stringResource(R.string.each_days_weight),
                )
            )
        }
    }
}

@Composable
private fun Measurements(body: BodyStats) {
    StatsSection(stringResource(R.string.measurements), Modifier.testTag("stats-measurements")) {
        body.measurements.forEachIndexed { index, girth ->
            if (index > 0) HorizontalDivider(color = KhepriTheme.colors.border)
            GirthRow(girth, body.units)
        }
    }
}

/** One girth: the latest, how far it has moved over the window, and its shape. */
@Composable
private fun GirthRow(girth: Girth, units: StatsUnits) {
    val last = girth.points.lastOrNull() ?: return
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            BodyText(girth.label)
            Text(
                units.lengthText(last.cm),
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = TABULAR),
                color = KhepriTheme.colors.foreground,
            )
            if (girth.points.size > 1) {
                val first = girth.points.first()
                val moved = signed(units.length(last.cm - first.cm), appLocale())
                QuietText(
                    stringResource(
                        R.string.x_x_since_x,
                        moved,
                        units.lengthUnit(),
                        dayAndMonth(first.date, appLocale()),
                    )
                )
            }
        }
        if (girth.points.size > 1) SmallLine(girth.points.map { trendPoint(it.date, it.cm) })
    }
}

/** "+1.5", "-1.5", or "0" for a move that rounds to nothing. */
internal fun signed(value: Double, locale: Locale): String {
    val text = upToOneDecimal(value, locale)
    return if (value > 0 && text != upToOneDecimal(0.0, locale)) "+$text" else text
}
