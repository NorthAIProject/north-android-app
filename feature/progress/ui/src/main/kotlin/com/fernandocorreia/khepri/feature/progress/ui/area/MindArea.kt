package com.fernandocorreia.khepri.feature.progress.ui.area

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.charts.ChartSeries
import com.fernandocorreia.khepri.core.charts.SeriesLines
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.oneDecimal
import com.fernandocorreia.khepri.feature.progress.domain.model.MindPage
import com.fernandocorreia.khepri.feature.progress.domain.model.MoodChart
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.Figure
import com.fernandocorreia.khepri.feature.progress.ui.components.FigureGrid
import com.fernandocorreia.khepri.feature.progress.ui.components.NO_VALUE
import com.fernandocorreia.khepri.feature.progress.ui.components.SeriesSection
import com.fernandocorreia.khepri.feature.progress.ui.components.spokenSeries
import kotlin.math.roundToInt

@Composable
internal fun MindArea(page: MindPage) {
    GroupedSection {
        FigureGrid(
            listOf(
                Figure(stringResource(R.string.check_ins), page.checkIns.toString()),
                Figure(stringResource(R.string.mood), page.avgMood?.let { oneDecimal(it) } ?: NO_VALUE),
                Figure(stringResource(R.string.energy), page.avgEnergy?.let { oneDecimal(it) } ?: NO_VALUE),
                Figure(stringResource(R.string.journal), page.journalEntries.toString()),
            )
        )
    }
    GroupedSection(Modifier.testTag("area-moods"), header = stringResource(R.string.mood_and_energy)) {
        val moods = page.moods
        if (moods == null) {
            GroupedRow { BodyText(stringResource(R.string.no_check_ins_in_this_window), quiet = true) }
        } else {
            GroupedRow { Moods(moods) }
        }
    }
    SeriesSection(stringResource(R.string.journal_entries), page.journal)
}

/** Mood and energy from 1 to 5. */
@Composable
private fun Moods(chart: MoodChart) {
    val mood = stringResource(R.string.mood)
    val energy = stringResource(R.string.energy)
    val series =
        listOf(
            ChartSeries(mood, chart.mood.map { it?.toDouble() }, KhepriTheme.colors.signal),
            ChartSeries(energy, chart.energy.map { it?.toDouble() }, KhepriTheme.colors.mutedForeground),
        )
    val spoken =
        listOf(
                spokenSeries(mood, chart.labels, chart.mood.map { it?.toString() }),
                spokenSeries(energy, chart.labels, chart.energy.map { it?.toString() }),
            )
            .joinToString(". ")
    Column(
        Modifier.fillMaxWidth().padding(vertical = KhepriTheme.spacing.sm),
        Arrangement.spacedBy(KhepriTheme.spacing.md),
    ) {
        SeriesLines(
            chart.labels,
            series,
            description = spoken,
            valueLabel = { it.roundToInt().toString() },
            modifier = Modifier.fillMaxWidth().height(200.dp),
            scale = MOODS,
            dots = true,
        )
    }
}

private val MOODS = 1.0..5.0
