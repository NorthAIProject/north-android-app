package com.fernandocorreia.khepri.feature.today.ui.myday

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.ShrinkingText
import com.fernandocorreia.khepri.core.ui.durationText
import com.fernandocorreia.khepri.core.ui.timeOfDay
import com.fernandocorreia.khepri.feature.today.domain.model.Day
import com.fernandocorreia.khepri.feature.today.domain.model.DaySleep
import java.time.ZoneId

/** iOS's sleep sheet, or a quiet line when no night was recorded. */
@Composable
internal fun SleepDetail(day: Day, zone: ZoneId) {
    val sleep = day.sleep
    if (sleep == null) {
        Quiet(stringResource(R.string.no_sleep_recorded_for_last_night))
    } else {
        SleepSummary(sleep, zone)
    }
}

/** iOS's sleep sheet: total and window, then for a tracked night the hypnogram and minutes per stage. */
@Composable
private fun SleepSummary(sleep: DaySleep, zone: ZoneId) {
    DetailColumn {
        ShrinkingText(durationText(sleep.totalMinutes), MaterialTheme.typography.displaySmall)
        val start = sleep.start
        val end = sleep.end
        if (start != null && end != null) {
            Quiet(stringResource(R.string.x_x, timeOfDay(start, zone), timeOfDay(end, zone)))
        }
        if (sleep.blocks.isNotEmpty()) {
            Hypnogram(hypnogram(sleep), Modifier.fillMaxWidth().height(64.dp).testTag("sleep-hypnogram"))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                STAGE_ORDER.forEach { stage -> StageRow(stage, sleep.stages[stage] ?: 0) }
            }
        }
    }
}

@Composable
private fun StageRow(stage: String, minutes: Int) {
    Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(stageColor(stage), CircleShape))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(stageName(stage)), modifier = Modifier.weight(1f))
        Text(stringResource(R.string.x_min, minutes), color = KhepriTheme.colors.mutedForeground)
    }
}
