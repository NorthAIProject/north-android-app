package com.fernandocorreia.khepri.feature.progress.ui.metric

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.charts.ChartSeries
import com.fernandocorreia.khepri.core.charts.SeriesBars
import com.fernandocorreia.khepri.core.charts.ValueBand
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.upToOneDecimal
import com.fernandocorreia.khepri.feature.progress.domain.model.ComparedWindow
import com.fernandocorreia.khepri.feature.progress.domain.model.Comparison
import com.fernandocorreia.khepri.feature.progress.domain.model.LabelledChart
import com.fernandocorreia.khepri.feature.progress.domain.model.MetricDetail
import com.fernandocorreia.khepri.feature.progress.domain.model.UsualBand
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.ChartRow
import com.fernandocorreia.khepri.feature.progress.ui.components.MeterRow
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText
import com.fernandocorreia.khepri.feature.progress.ui.components.TABULAR
import com.fernandocorreia.khepri.feature.progress.ui.components.spokenSeries
import com.fernandocorreia.khepri.feature.progress.ui.insights.Highlights
import com.fernandocorreia.khepri.feature.progress.ui.page.AnswerScreen
import com.fernandocorreia.khepri.feature.progress.ui.page.PageEvent
import com.fernandocorreia.khepri.feature.progress.ui.page.PageUiState
import com.fernandocorreia.khepri.feature.progress.ui.page.ReloadOnStart

@Composable
fun MetricScreen(viewModel: MetricViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ReloadOnStart { viewModel.onEvent(PageEvent.Reload) }
    MetricContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun MetricContent(
    state: PageUiState<MetricDetail>,
    onEvent: (PageEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    AnswerScreen(state.answer.value?.label.orEmpty(), state, onEvent, "metric", modifier) { metric ->
        Headline(metric)
        GroupedSection(Modifier.testTag("metric-chart")) {
            val chart = metric.chart
            if (chart != null) MetricChart(metric.label, chart, metric.usual)
            else GroupedRow { BodyText(emptyText(metric), quiet = true) }
        }
        metric.usual?.let { usual ->
            GroupedSection(
                header = stringResource(R.string.against_your_usual),
                footer = stringResource(R.string.your_usual_is_the_shaded_band_your_last),
            ) {
                GroupedRow { BodyText(usual.text) }
            }
        }
        metric.comparison?.let { Compared(it) }
        Highlights(metric.highlights)
    }
}

@Composable
private fun Headline(metric: MetricDetail) {
    GroupedSection {
        GroupedRow(Modifier.testTag("metric-headline")) {
            Column(Modifier.weight(1f), Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
                Eyebrow(metric.rangeLabel)
                Text(
                    metric.headline,
                    style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = TABULAR),
                )
                metric.trend?.let { BodyText(it, quiet = true) }
                if (metric.note.isNotEmpty()) QuietText(metric.note)
            }
        }
    }
}

@Composable
private fun MetricChart(title: String, chart: LabelledChart, usual: UsualBand?) {
    val locale = appLocale()
    val values = chart.series.firstOrNull()?.values.orEmpty()
    ChartRow {
        SeriesBars(
            labels = chart.labels,
            series = listOf(ChartSeries(title, values, KhepriTheme.colors.signal)),
            description = spokenSeries(title, chart.labels, values.map { upToOneDecimal(it, locale) }),
            valueLabel = { upToOneDecimal(it, locale) },
            modifier = it,
            band = usual?.let { band -> ValueBand(band.low, band.high) },
        )
    }
}

@Composable
private fun Compared(comparison: Comparison) {
    GroupedSection(Modifier.testTag("metric-comparison"), header = stringResource(R.string.compared_with_before)) {
        Window(comparison.current, isCurrent = true)
        Window(comparison.prior, isCurrent = false)
    }
}

@Composable
private fun Window(window: ComparedWindow, isCurrent: Boolean) {
    MeterRow(
        window.label,
        window.value,
        window.pct / PERCENT,
        color = if (isCurrent) KhepriTheme.colors.signal else KhepriTheme.colors.mutedForeground,
        valueColor = if (isCurrent) KhepriTheme.colors.foreground else KhepriTheme.colors.mutedForeground,
    )
}

@Composable
private fun emptyText(metric: MetricDetail): String =
    stringResource(
        if (metric.isFromHealth) R.string.nothing_from_health_connect_in_window
        else R.string.nothing_logged_for_this_window
    )

private const val PERCENT = 100.0
