package com.fernandocorreia.khepri.feature.progress.ui.areas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.charts.Sparkline
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.isLargeText
import com.fernandocorreia.khepri.feature.progress.domain.model.AreaWeeks
import com.fernandocorreia.khepri.feature.progress.domain.model.AreasByWeek
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText
import com.fernandocorreia.khepri.feature.progress.ui.page.AnswerScreen
import com.fernandocorreia.khepri.feature.progress.ui.page.PageEvent
import com.fernandocorreia.khepri.feature.progress.ui.page.PageUiState
import com.fernandocorreia.khepri.feature.progress.ui.page.ReloadOnStart

@Composable
fun AreasByWeekScreen(viewModel: AreasByWeekViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ReloadOnStart { viewModel.onEvent(PageEvent.Reload) }
    AreasByWeekContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun AreasByWeekContent(
    state: PageUiState<AreasByWeek>,
    onEvent: (PageEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    AnswerScreen(stringResource(R.string.areas_by_week), state, onEvent, "areas", modifier) { areas ->
        if (areas.focus.isNotEmpty()) {
            GroupedSection(header = stringResource(R.string.this_weeks_focus)) {
                areas.focus.forEach { GroupedRow { BodyText(it) } }
            }
        }
        GroupedSection(footer = stringResource(R.string.each_line_is_one_week_monday_to_sunday)) {
            areas.areas.forEach { AreaRow(it) }
        }
    }
}

@Composable
private fun AreaRow(area: AreaWeeks) {
    val spoken = area.spoken()
    val isStacked = isLargeText()
    GroupedRow(Modifier.testTag("areas-${area.key}").clearAndSetSemantics { contentDescription = spoken }) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(area.label, style = MaterialTheme.typography.titleMedium)
                if (area.points != null && area.verdict.isNotEmpty()) Eyebrow(area.verdict)
            }
            QuietText(
                area.points?.let { stringResource(R.string.x_this_week, it) }
                    ?: stringResource(R.string.not_enough_logged_this_week_2)
            )
            if (isStacked && area.weeks.any { it != null }) Weeks(area, Modifier.fillMaxWidth().height(LINE_HEIGHT))
        }
        if (!isStacked) Weeks(area, Modifier.size(LINE_WIDTH, LINE_HEIGHT))
    }
}

/** A week with too little logged is a gap in the line, not a zero. */
@Composable
private fun Weeks(area: AreaWeeks, modifier: Modifier = Modifier) {
    Sparkline(area.weeks.map { it?.toDouble() }, modifier, scale = SCORES, dots = true)
}

@Composable
private fun AreaWeeks.spoken(): String {
    val now =
        points?.let { stringResource(R.string.x_this_week_x, it, verdict) }
            ?: stringResource(R.string.not_enough_logged_this_week)
    val scores = weeks.filterNotNull().joinToString(", ").ifEmpty { stringResource(R.string.none_yet) }
    return stringResource(R.string.x_x_weekly_scores_x, label, now, scores)
}

private val SCORES = 0.0..100.0
private val LINE_WIDTH = 110.dp
private val LINE_HEIGHT = 36.dp
