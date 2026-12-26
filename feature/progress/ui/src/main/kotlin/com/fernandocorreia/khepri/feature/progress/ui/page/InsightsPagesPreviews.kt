package com.fernandocorreia.khepri.feature.progress.ui.page

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.progress.domain.model.ActiveDay
import com.fernandocorreia.khepri.feature.progress.domain.model.AreaWeeks
import com.fernandocorreia.khepri.feature.progress.domain.model.AreasByWeek
import com.fernandocorreia.khepri.feature.progress.domain.model.Consistency
import com.fernandocorreia.khepri.feature.progress.domain.model.LabelledChart
import com.fernandocorreia.khepri.feature.progress.domain.model.LabelledSeries
import com.fernandocorreia.khepri.feature.progress.domain.model.MetricDetail
import com.fernandocorreia.khepri.feature.progress.domain.model.Timeline
import com.fernandocorreia.khepri.feature.progress.domain.model.TimelineEntry
import com.fernandocorreia.khepri.feature.progress.domain.model.UsualBand
import com.fernandocorreia.khepri.feature.progress.ui.areas.AreasByWeekContent
import com.fernandocorreia.khepri.feature.progress.ui.block.StatsBlock
import com.fernandocorreia.khepri.feature.progress.ui.consistency.ConsistencyContent
import com.fernandocorreia.khepri.feature.progress.ui.metric.MetricContent
import com.fernandocorreia.khepri.feature.progress.ui.stats.shown
import com.fernandocorreia.khepri.feature.progress.ui.timeline.TimelineContent
import com.fernandocorreia.khepri.feature.progress.ui.timeline.TimelineUiState
import java.time.Instant
import java.time.LocalDate

@Suppress("MagicNumber")
private val previewMetric =
    MetricDetail(
        "Sleep",
        "Last 7 days",
        "7.3 h",
        "Up 5%",
        "average a night",
        chart = LabelledChart(listOf("Mon", "Tue", "Wed"), listOf(LabelledSeries("Sleep", listOf(7.9, 6.8, 7.4)))),
        usual = UsualBand(6.6, 7.8, "Your usual is 7.2 h a night."),
        comparison = null,
        highlights = listOf("Best night: Monday, 7.9 h."),
        isFromHealth = false,
    )

@Suppress("MagicNumber")
private val previewAreas =
    AreasByWeek(
        listOf(
            AreaWeeks("body", "Body", 72, "OK", listOf(60, 64, null, 70, 75, 72)),
            AreaWeeks("nutrition", "Nutrition", null, "", listOf(null, null)),
        ),
        focus = listOf("Sleep before midnight"),
    )

@Suppress("MagicNumber")
private val previewConsistency =
    Consistency(
        days =
            List(82) {
                ActiveDay(LocalDate.ofEpochDay(0).plusDays(it.toLong()), trained = it % 3 == 0, checkedIn = it % 2 == 0)
            },
        currentStreak = 4,
        longestStreak = 14,
        longestGap = 3,
        bestWeek = 6,
        thisWeek = 4,
        usualPerWeek = 4.5,
        checkInStreak = 9,
    )

private val previewTimeline =
    Timeline(
        listOf(TimelineEntry("Workout", Instant.EPOCH, "Push day", "52 minutes, 14 sets")),
        filters = emptyList(),
        isCut = false,
    )

@Preview @Composable private fun LoadingPreview() = KhepriTheme { MetricContent(PageUiState(), onEvent = {}) }

@Preview
@Composable
private fun FailedPreview() {
    val failed = StatsBlock<Nothing>(Loadable.Failed(AppError.Network(interrupted = false)))
    KhepriTheme { MetricContent(PageUiState(failed), onEvent = {}) }
}

@Preview
@Composable
private fun MetricPreview() = KhepriTheme { MetricContent(PageUiState(shown(previewMetric)), onEvent = {}) }

@Preview
@Composable
private fun AreasPreview() = KhepriTheme { AreasByWeekContent(PageUiState(shown(previewAreas)), onEvent = {}) }

@Preview
@Composable
private fun ConsistencyPreview() = KhepriTheme {
    ConsistencyContent(PageUiState(shown(previewConsistency)), onEvent = {})
}

@Preview
@Composable
private fun TimelinePreview() = KhepriTheme {
    TimelineContent(TimelineUiState(shown(previewTimeline)), onEvent = {})
}
