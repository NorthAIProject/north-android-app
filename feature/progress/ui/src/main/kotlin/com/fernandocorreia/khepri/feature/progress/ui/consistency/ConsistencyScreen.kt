package com.fernandocorreia.khepri.feature.progress.ui.consistency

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
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.oneDecimal
import com.fernandocorreia.khepri.feature.progress.domain.model.Consistency
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.Figure
import com.fernandocorreia.khepri.feature.progress.ui.components.FigureGrid
import com.fernandocorreia.khepri.feature.progress.ui.components.TABULAR
import com.fernandocorreia.khepri.feature.progress.ui.page.AnswerScreen
import com.fernandocorreia.khepri.feature.progress.ui.page.PageEvent
import com.fernandocorreia.khepri.feature.progress.ui.page.PageUiState
import com.fernandocorreia.khepri.feature.progress.ui.page.ReloadOnStart

@Composable
fun ConsistencyScreen(viewModel: ConsistencyViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ReloadOnStart { viewModel.onEvent(PageEvent.Reload) }
    ConsistencyContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun ConsistencyContent(
    state: PageUiState<Consistency>,
    onEvent: (PageEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    AnswerScreen(stringResource(R.string.consistency), state, onEvent, "consistency", modifier) { consistency ->
        ThisWeek(consistency)
        GroupedSection(
            Modifier.testTag("consistency-weeks"),
            header = stringResource(R.string.twelve_weeks),
            footer = stringResource(R.string.a_day_counts_with_a_finished_workout),
        ) {
            GroupedRow {
                Column(Modifier.weight(1f), Arrangement.spacedBy(KhepriTheme.spacing.md)) {
                    DayGrid(consistency)
                    DayKeys()
                }
            }
        }
        GroupedSection(Modifier.testTag("consistency-streaks")) { FigureGrid(streaks(consistency)) }
    }
}

@Composable
private fun ThisWeek(consistency: Consistency) {
    GroupedSection(header = stringResource(R.string.this_week_2)) {
        GroupedRow {
            Column(Modifier.weight(1f), Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
                Text(
                    stringResource(R.string.x_of_7, consistency.thisWeek),
                    style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = TABULAR),
                )
                val usual = consistency.usualPerWeek
                BodyText(
                    if (usual == null) stringResource(R.string.active_days_so_far_this_week)
                    else stringResource(R.string.active_days_so_far_usually_x_a_week, oneDecimal(usual)),
                    quiet = true,
                )
            }
        }
    }
}

@Composable
private fun streaks(consistency: Consistency): List<Figure> =
    listOfNotNull(
        Figure(stringResource(R.string.current_streak), daysText(consistency.currentStreak)),
        Figure(stringResource(R.string.longest_streak), daysText(consistency.longestStreak)),
        Figure(stringResource(R.string.longest_gap), daysText(consistency.longestGap)),
        Figure(stringResource(R.string.best_week), stringResource(R.string.x_of_7, consistency.bestWeek)),
        if (consistency.checkInStreak > 0) {
            Figure(stringResource(R.string.check_in_streak_2), daysText(consistency.checkInStreak))
        } else null,
    )

@Composable
private fun daysText(days: Int): String =
    if (days == 1) stringResource(R.string.text_1_day) else stringResource(R.string.x_days, days)
