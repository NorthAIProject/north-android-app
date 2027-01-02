package com.fernandocorreia.khepri.feature.progress.ui.check.trends

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.charts.DatedRange
import com.fernandocorreia.khepri.core.charts.DatedValue
import com.fernandocorreia.khepri.core.charts.RangeTrendChart
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.MenuRow
import com.fernandocorreia.khepri.core.ui.PageFrame
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionTopBar
import com.fernandocorreia.khepri.core.ui.Segment
import com.fernandocorreia.khepri.core.ui.Segments
import com.fernandocorreia.khepri.core.ui.StalenessLine
import com.fernandocorreia.khepri.core.ui.SwitchRow
import com.fernandocorreia.khepri.core.ui.abbreviatedDate
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.dayAndMonth
import com.fernandocorreia.khepri.core.ui.upToOneDecimal
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyScan
import com.fernandocorreia.khepri.feature.progress.domain.model.PoseState
import com.fernandocorreia.khepri.feature.progress.domain.model.Span
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.domain.model.TrendMetric
import com.fernandocorreia.khepri.feature.progress.domain.model.TrendPoint
import com.fernandocorreia.khepri.feature.progress.domain.model.length
import com.fernandocorreia.khepri.feature.progress.domain.model.weight
import com.fernandocorreia.khepri.feature.progress.ui.R as ProgressR
import com.fernandocorreia.khepri.feature.progress.ui.check.label
import com.fernandocorreia.khepri.feature.progress.ui.check.percentText
import com.fernandocorreia.khepri.feature.progress.ui.check.weightRange
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.NothingHere
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText
import com.fernandocorreia.khepri.feature.progress.ui.components.lengthText
import com.fernandocorreia.khepri.feature.progress.ui.components.lengthUnit
import com.fernandocorreia.khepri.feature.progress.ui.components.weightText
import com.fernandocorreia.khepri.feature.progress.ui.components.weightUnit

/** How each number of the checks moves over time, and the scans. */
@Composable
fun TrendsScreen(viewModel: TrendsViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    TrendsContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun TrendsContent(state: TrendsUiState, onEvent: (TrendsEvent) -> Unit, modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier.testTag("progress-trends-page"),
        containerColor = KhepriTheme.colors.background,
        contentColor = KhepriTheme.colors.foreground,
        topBar = { SectionTopBar(stringResource(R.string.progress_trends), { onEvent(TrendsEvent.Back) }) },
    ) { padding ->
        PageFrame(
            state.page,
            onRefresh = { onEvent(TrendsEvent.Refresh) },
            tag = "progress-trends-page",
            modifier = Modifier.padding(padding),
        ) { page ->
            Column(
                Modifier.fillMaxSize()
                    .testTag("progress-trends-scroll")
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(KhepriTheme.spacing.lg),
                verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
            ) {
                state.page.stale?.let { StalenessLine(it) }
                ChoiceSection(state, page, onEvent)
                TrendSection(state, page)
                ScansSection(page.scans, state, onEvent)
            }
        }
    }
    ScanQuestions(state, onEvent)
}

@Composable
private fun ChoiceSection(state: TrendsUiState, page: TrendsPage, onEvent: (TrendsEvent) -> Unit) {
    val hasPoses = state.hasPoses(page)
    GroupedSection(footer = if (hasPoses) stringResource(R.string.progress_trend_pose) else null) {
        MenuRow(
            stringResource(R.string.progress_trend_metric),
            stringResource(state.metric.label),
            TrendMetric.entries.map { it to stringResource(it.label) },
            state.metric,
            state.overlay == TrendsOverlay.Metric,
            onOpen = { onEvent(TrendsEvent.Show(TrendsOverlay.Metric)) },
            onDismiss = { onEvent(TrendsEvent.Show(null)) },
            onPick = { onEvent(TrendsEvent.Metric(it)) },
            tag = "trends-metric",
        )
        if (hasPoses) {
            ControlRow {
                Segments(
                    PoseState.entries.map { Segment(it, stringResource(it.label), "trends-${it.name.lowercase()}") },
                    state.pose,
                    onSelect = { onEvent(TrendsEvent.Standing(it)) },
                )
            }
        }
    }
}

@Composable
private fun TrendSection(state: TrendsUiState, page: TrendsPage) {
    val stretches = state.stretches(page)
    val scans = state.marks(page)
    var isTable by rememberSaveable { mutableStateOf(false) }
    if (stretches.isEmpty() && scans.isEmpty()) {
        NothingHere(
            ProgressR.drawable.ic_timeline,
            stringResource(state.metric.label),
            stringResource(R.string.progress_trend_empty),
            Modifier.testTag("trends-empty"),
        )
        return
    }
    GroupedSection(Modifier.testTag("trends-chart")) {
        GroupedRow {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
                QuietText(state.metric.unit(state.units))
                Chart(stretches, scans, state)
                if (stretches.size > 1) QuietText("┆ ${stringResource(R.string.progress_trend_break)}")
                if (scans.isNotEmpty()) QuietText("◆ ${stringResource(R.string.progress_trend_scan)}")
            }
        }
        SwitchRow(
            stringResource(R.string.progress_trend_table),
            isTable,
            { isTable = it },
            Modifier.testTag("trends-table"),
        )
        if (isTable) Table(stretches, scans, state)
    }
}

@Composable
private fun Chart(stretches: List<List<TrendPoint>>, scans: List<BodyScan>, state: TrendsUiState) {
    val locale = appLocale()
    val metric = state.metric
    val units = state.units
    val latest = stretches.lastOrNull()?.lastOrNull()
    val said =
        listOfNotNull(
            stringResource(metric.label),
            latest?.let { "${abbreviatedDate(it.date, locale)}: ${metric.text(it.range, units)}" },
        )
    RangeTrendChart(
        stretches.map { stretch -> stretch.map { it.drawn(metric, units) } },
        scans.map { DatedValue(it.scannedOn, it.bodyFatPct) },
        description = said.joinToString(". "),
        dateLabel = { dayAndMonth(it, locale) },
        valueLabel = { upToOneDecimal(it, locale) },
        modifier = Modifier.fillMaxWidth().height(220.dp),
    )
}

/** The same points in words, the newest first, for whoever does not read them off a chart. */
@Composable
private fun Table(stretches: List<List<TrendPoint>>, scans: List<BodyScan>, state: TrendsUiState) {
    val locale = appLocale()
    val scan = stringResource(R.string.progress_trend_scan)
    val points = stretches.flatten().map { it.date to state.metric.text(it.range, state.units) }
    val marks = scans.map { it.scannedOn to "$scan ${it.percentText(locale)}" }
    (points + marks)
        .sortedByDescending { it.first }
        .forEach { (date, value) ->
            GroupedRow {
                FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween) {
                    BodyText(abbreviatedDate(date, locale), quiet = true)
                    BodyText(value)
                }
            }
        }
}

internal val TrendMetric.label: Int
    get() =
        when (this) {
            TrendMetric.BodyFat -> R.string.progress_trend_fat
            TrendMetric.Waist -> R.string.waist
            TrendMetric.Weight -> R.string.weight
            TrendMetric.LeanMass -> R.string.progress_trend_lean
        }

@Composable
private fun TrendMetric.unit(units: StatsUnits): String =
    when (this) {
        TrendMetric.BodyFat -> "%"
        TrendMetric.Waist -> units.lengthUnit()
        TrendMetric.Weight,
        TrendMetric.LeanMass -> units.weightUnit()
    }

@Composable
private fun TrendMetric.text(range: Span, units: StatsUnits): String =
    when (this) {
        TrendMetric.BodyFat -> range.percentText(appLocale())
        TrendMetric.LeanMass -> units.weightRange(range)
        TrendMetric.Waist -> units.lengthText(range.low)
        TrendMetric.Weight -> units.weightText(range.low)
    }

private fun TrendPoint.drawn(metric: TrendMetric, units: StatsUnits): DatedRange {
    fun inUnits(value: Double) =
        when (metric) {
            TrendMetric.BodyFat -> value
            TrendMetric.Waist -> units.length(value)
            TrendMetric.Weight,
            TrendMetric.LeanMass -> units.weight(value)
        }
    return DatedRange(date, inUnits(range.low), inUnits(range.middle), inUnits(range.high))
}

@Preview
@Composable
private fun TrendsPreview() {
    KhepriTheme { TrendsContent(previewTrends, onEvent = {}) }
}
