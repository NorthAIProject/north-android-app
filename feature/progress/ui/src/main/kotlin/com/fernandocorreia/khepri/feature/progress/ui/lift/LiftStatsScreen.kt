package com.fernandocorreia.khepri.feature.progress.ui.lift

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionTopBar
import com.fernandocorreia.khepri.core.ui.Segment
import com.fernandocorreia.khepri.core.ui.Segments
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsRange
import com.fernandocorreia.khepri.feature.progress.ui.R as ProgressR
import com.fernandocorreia.khepri.feature.progress.ui.components.BlockContent
import com.fernandocorreia.khepri.feature.progress.ui.components.MissingData
import com.fernandocorreia.khepri.feature.progress.ui.components.StatsPage
import com.fernandocorreia.khepri.feature.progress.ui.components.StatsSection

/**
 * iOS `TrainingStatsLiftScreen`: one lift looking back, day by day with its records and the plan's changes marked, and
 * the heaviest set at each rep count. It links to the same lift looking ahead.
 */
@Composable
fun LiftStatsScreen(viewModel: LiftStatsViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleStartEffect(viewModel) {
        viewModel.onEvent(LiftStatsEvent.Reload)
        onStopOrDispose {}
    }
    LiftStatsContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun LiftStatsContent(
    state: LiftStatsUiState,
    onEvent: (LiftStatsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.testTag("lift-stats-screen"),
        containerColor = KhepriTheme.colors.background,
        contentColor = KhepriTheme.colors.foreground,
        topBar = { SectionTopBar(state.name, onBack = { onEvent(LiftStatsEvent.Back) }) },
    ) { padding ->
        StatsPage(
            refreshing = state.pulling,
            onRefresh = { onEvent(LiftStatsEvent.Refresh) },
            unavailable = state.isUnavailable,
            refreshError = state.refreshError,
            scroll = rememberScrollState(),
            modifier = Modifier.padding(padding),
        ) {
            History(state, onEvent)
            RecordsSection(state, onEvent)
            if (state.linksToHorizon) {
                GroupedSection {
                    NavigationRow(
                        stringResource(R.string.where_this_lift_is_heading),
                        { onEvent(LiftStatsEvent.OpenHorizon) },
                        Modifier.testTag("lift-horizon"),
                        icon = painterResource(ProgressR.drawable.ic_horizon),
                    )
                }
            }
        }
    }
}

/** The windows stay whatever the block says: a longer one may hold the line a shorter one lacks. */
@Composable
private fun History(state: LiftStatsUiState, onEvent: (LiftStatsEvent) -> Unit) {
    StatsSection(
        title = null,
        modifier = Modifier.testTag("lift-history"),
        notes =
            if (state.lift == null) emptyList()
            else
                listOf(
                    stringResource(R.string.the_best_set_of_each_day_estimated_from),
                    stringResource(R.string.the_trend_is_read_over_the_last_eight),
                ),
    ) {
        Segments(
            listOf(
                Segment(StatsRange.Month, stringResource(R.string.month), "lift-range-month"),
                Segment(StatsRange.Quarter, stringResource(R.string.text_3_months), "lift-range-quarter"),
                Segment(StatsRange.Year, stringResource(R.string.year), "lift-range-year"),
            ),
            selected = state.range,
            onSelect = { onEvent(LiftStatsEvent.PickRange(it)) },
        )
        BlockContent(state.strength, "lift-strength", onRetry = { onEvent(LiftStatsEvent.RetryStrength) }) { strength ->
            val lift = state.lift
            if (lift == null) {
                MissingData(emptyList(), stringResource(R.string.only_your_most_trained_lifts_have_a_line))
            } else {
                LiftLine(lift, strength.revisions, strength.units)
            }
        }
    }
}
