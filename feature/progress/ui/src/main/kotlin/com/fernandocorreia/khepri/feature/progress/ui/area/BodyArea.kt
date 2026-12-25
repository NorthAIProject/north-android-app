package com.fernandocorreia.khepri.feature.progress.ui.area

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.oneDecimal
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyPage
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyStats
import com.fernandocorreia.khepri.feature.progress.ui.block.StatsBlock
import com.fernandocorreia.khepri.feature.progress.ui.components.Figure
import com.fernandocorreia.khepri.feature.progress.ui.components.FigureGrid
import com.fernandocorreia.khepri.feature.progress.ui.components.NO_VALUE
import com.fernandocorreia.khepri.feature.progress.ui.components.SeriesSection
import com.fernandocorreia.khepri.feature.progress.ui.components.ValueRow
import com.fernandocorreia.khepri.feature.progress.ui.components.hoursText

@Composable
internal fun BodyArea(page: BodyPage, trend: StatsBlock<BodyStats>, range: String, onRetryTrend: () -> Unit) {
    val quality = page.quality
    GroupedSection(
        footer =
            quality
                ?.takeIf { it.nights < page.nights }
                ?.let { stringResource(R.string.quality_is_the_average_of_the_x_nights, it.nights) }
    ) {
        FigureGrid(
            listOf(
                Figure(stringResource(R.string.water), litresText(page.totalWaterMl)),
                Figure(stringResource(R.string.nights), page.nights.toString()),
                Figure(stringResource(R.string.sleep), page.avgSleepMinutes?.let { hoursText(it) } ?: NO_VALUE),
                Figure(
                    stringResource(R.string.quality),
                    quality?.let { stringResource(R.string.value_out_of_5, oneDecimal(it.average)) } ?: NO_VALUE,
                ),
            )
        )
    }
    SeriesSection(stringResource(R.string.water_ml), page.water, color = KhepriTheme.colors.dayWater)
    SeriesSection(
        stringResource(R.string.hours_slept),
        page.sleep,
        asLine = true,
        color = KhepriTheme.colors.daySleep,
    )
    WeightTrendSections(trend, followsWindow = trendRange(range) != null, onRetry = onRetryTrend)
    if (page.habits.isNotEmpty()) Habits(page)
}

@Composable
private fun Habits(page: BodyPage) {
    GroupedSection(
        Modifier.testTag("area-habits"),
        header = stringResource(R.string.habits_x_x_kept, page.adherence),
    ) {
        page.habits.forEach { habit ->
            ValueRow(
                habit.name,
                stringResource(R.string.x_x_10, habit.pct),
                note = stringResource(R.string.x_of_x_x_day_streak, habit.kept, habit.scheduled, habit.streak),
            )
        }
    }
}

/** "11.2 L". */
@Composable private fun litresText(ml: Int): String = oneDecimal(ml / ML_PER_LITRE) + stringResource(R.string.l)

private const val ML_PER_LITRE = 1000.0
