package com.fernandocorreia.khepri.feature.progress.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.charts.ChartSeries
import com.fernandocorreia.khepri.core.charts.SeriesBars
import com.fernandocorreia.khepri.core.charts.SeriesLines
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.upToOneDecimal
import com.fernandocorreia.khepri.feature.progress.domain.model.LabelledChart

/**
 * A titled chart of the server's values as bars, or as a line with [asLine], where a zero is a slot with nothing logged
 * and so a gap. Without a [chart] it says nothing was logged.
 */
@Composable
internal fun SeriesSection(
    title: String,
    chart: LabelledChart?,
    modifier: Modifier = Modifier,
    asLine: Boolean = false,
    color: Color = KhepriTheme.colors.signal,
) {
    GroupedSection(modifier, header = title) {
        if (chart == null) {
            GroupedRow { BodyText(stringResource(R.string.nothing_logged_in_this_window), quiet = true) }
        } else {
            GroupedRow { SeriesChart(title, chart, asLine, listOf(color, KhepriTheme.colors.mutedForeground)) }
        }
    }
}

@Composable
private fun SeriesChart(title: String, chart: LabelledChart, asLine: Boolean, colors: List<Color>) {
    val locale = appLocale()
    val series =
        chart.series.mapIndexed { index, series ->
            val values = if (asLine) series.values.map { value -> value.takeIf { it > 0 } } else series.values
            ChartSeries(series.label, values, colors[index % colors.size])
        }
    val spoken =
        series.joinToString(". ") { one ->
            val name = if (series.size > 1) "$title, ${one.label}" else title
            spokenSeries(name, chart.labels, one.values.map { value -> value?.let { upToOneDecimal(it, locale) } })
        }
    val valueLabel = { value: Double -> upToOneDecimal(value, locale) }
    Column(
        Modifier.fillMaxWidth().padding(vertical = KhepriTheme.spacing.sm),
        Arrangement.spacedBy(KhepriTheme.spacing.md),
    ) {
        val size = Modifier.fillMaxWidth().height(CHART_HEIGHT)
        if (asLine) SeriesLines(chart.labels, series, spoken, valueLabel, size, dots = true)
        else SeriesBars(chart.labels, series, spoken, valueLabel, size)
    }
}

private val CHART_HEIGHT = 180.dp
