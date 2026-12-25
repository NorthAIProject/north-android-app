package com.fernandocorreia.khepri.feature.progress.ui.area

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.durationText
import com.fernandocorreia.khepri.feature.progress.domain.model.DatedAmount
import com.fernandocorreia.khepri.feature.progress.domain.model.SleepPage
import com.fernandocorreia.khepri.feature.progress.domain.model.SleepStage
import com.fernandocorreia.khepri.feature.progress.ui.R as ProgressR
import com.fernandocorreia.khepri.feature.progress.ui.components.DatedBars
import com.fernandocorreia.khepri.feature.progress.ui.components.Figure
import com.fernandocorreia.khepri.feature.progress.ui.components.FigureGrid
import com.fernandocorreia.khepri.feature.progress.ui.components.MeterRow
import com.fernandocorreia.khepri.feature.progress.ui.components.NothingHere
import com.fernandocorreia.khepri.feature.progress.ui.components.ValueRow
import com.fernandocorreia.khepri.feature.progress.ui.components.shareText
import kotlin.math.roundToInt

@Composable
internal fun SleepArea(page: SleepPage) {
    if (page.nights.isEmpty()) {
        NothingHere(
            ProgressR.drawable.ic_sleep,
            stringResource(R.string.no_sleep_in_this_window),
            stringResource(R.string.sync_health_connect_or_log_a_night),
            Modifier.testTag("area-empty"),
        )
        return
    }
    val schedule = page.schedule
    GroupedSection {
        FigureGrid(
            listOfNotNull(
                Figure(
                    stringResource(R.string.average),
                    durationText(page.avgMinutes),
                    stringResource(R.string.x_nights, page.nights.size),
                ),
                Figure(
                    stringResource(R.string.sleep_debt),
                    durationText(page.debtMinutes),
                    stringResource(R.string.last_7_nights),
                ),
                Figure(
                    stringResource(R.string.text_8h_or_more),
                    stringResource(R.string.x_x_9, page.nightsOnTarget, page.nights.size),
                ),
                schedule?.let {
                    Figure(stringResource(R.string.bedtime), it.bedtime, stringResource(R.string.up_at_x, it.wake))
                },
            )
        )
    }
    Nights(page)
    if (schedule != null || page.weekdayAvgMinutes != null || page.weekendAvgMinutes != null) Schedule(page)
    if (page.stages.isNotEmpty()) {
        GroupedSection(Modifier.testTag("area-stages"), header = stringResource(R.string.stages)) {
            page.stages.forEach {
                MeterRow(
                    stringResource(it.stage.label),
                    shareText(it.share),
                    it.share,
                    color = KhepriTheme.colors.daySleep,
                )
            }
        }
    }
}

/** A night short of the target is fainter, and the target is the dashed line. */
@Composable
private fun Nights(page: SleepPage) {
    val title = stringResource(R.string.each_night)
    val short = page.nights.indices.filterTo(mutableSetOf()) { page.nights[it].minutes < page.targetMinutes }
    GroupedSection(Modifier.testTag("area-nights"), header = title) {
        DatedBars(
            title,
            page.nights.map { DatedAmount(it.date, it.minutes.toDouble()) },
            KhepriTheme.colors.daySleep,
            height = 180.dp,
            value = { it / MINUTES_PER_HOUR },
            target = page.targetMinutes / MINUTES_PER_HOUR,
            faded = short,
        ) {
            durationText(it.roundToInt())
        }
    }
}

@Composable
private fun Schedule(page: SleepPage) {
    GroupedSection(
        Modifier.testTag("area-schedule"),
        header = stringResource(R.string.schedule),
        footer = stringResource(R.string.how_much_bedtime_and_wake_time_vary),
    ) {
        page.schedule?.let {
            ValueRow(stringResource(R.string.bedtime), spreadText(it.bedtime, it.bedtimeSpreadMinutes))
            ValueRow(stringResource(R.string.wake_time), spreadText(it.wake, it.wakeSpreadMinutes))
        }
        page.weekdayAvgMinutes?.let { ValueRow(stringResource(R.string.weekdays), durationText(it)) }
        page.weekendAvgMinutes?.let { ValueRow(stringResource(R.string.weekends), durationText(it)) }
    }
}

/** "23:10 ±35m". */
@Composable private fun spreadText(time: String, minutes: Int): String = "$time ±${durationText(minutes)}"

private val SleepStage.label: Int
    get() =
        when (this) {
            SleepStage.Deep -> R.string.deep
            SleepStage.Rem -> R.string.rem
            SleepStage.Core -> R.string.core_2
        }

private const val MINUTES_PER_HOUR = 60.0
