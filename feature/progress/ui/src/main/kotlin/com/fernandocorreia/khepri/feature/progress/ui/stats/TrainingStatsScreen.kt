package com.fernandocorreia.khepri.feature.progress.ui.stats

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionTopBar
import com.fernandocorreia.khepri.feature.progress.ui.components.StatsPage

/** iOS `TrainingStatsScreen`: whether the plan was done and whether it worked. */
@Composable
fun TrainingStatsScreen(viewModel: TrainingStatsViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleStartEffect(viewModel) {
        viewModel.onEvent(TrainingStatsEvent.Reload)
        onStopOrDispose {}
    }
    TrainingStatsContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun TrainingStatsContent(
    state: TrainingStatsUiState,
    onEvent: (TrainingStatsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.testTag("training-stats-screen"),
        containerColor = KhepriTheme.colors.background,
        contentColor = KhepriTheme.colors.foreground,
        topBar = {
            SectionTopBar(
                stringResource(R.string.training_stats),
                onBack = { onEvent(TrainingStatsEvent.Back) },
            )
        },
    ) { padding ->
        StatsPage(
            refreshing = state.pulling,
            onRefresh = { onEvent(TrainingStatsEvent.Refresh) },
            unavailable = state.isUnavailable,
            refreshError = state.refreshError,
            scroll = rememberScrollState(),
            modifier = Modifier.padding(padding),
        ) {
            ChangesSection(state, onEvent)
            PlanSection(state, onEvent)
            StrengthSection(state, onEvent)
            BalanceSections(state, onEvent)
            BodySections(state, onEvent)
        }
    }
}
