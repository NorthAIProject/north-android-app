package com.fernandocorreia.khepri.feature.progress.ui.stats

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.ScreenAsk
import com.fernandocorreia.khepri.core.navigation.ui.ConsumeAsks
import com.fernandocorreia.khepri.core.ui.LocalReduceMotion
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.ShrinkingText
import com.fernandocorreia.khepri.core.ui.sectionTopBarColors
import com.fernandocorreia.khepri.feature.progress.ui.components.StatsPage
import kotlinx.coroutines.launch

/**
 * The Progress tab's root until the rest of iOS's Progress is ported: whether the plan was done and whether it worked.
 * Reloads on appear, on pull, when the tab is picked again and after a write that moves it.
 */
@Composable
fun TrainingStatsScreen(modifier: Modifier = Modifier, viewModel: TrainingStatsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val reduceMotion = LocalReduceMotion.current
    ConsumeAsks(pick = { (it as? ScreenAsk.ReloadRoot)?.takeIf { ask -> ask.tab == AppTab.Progress } }) {
        viewModel.onEvent(TrainingStatsEvent.Reload)
        scope.launch { if (reduceMotion) scroll.scrollTo(0) else scroll.animateScrollTo(0) }
    }
    LifecycleStartEffect(viewModel) {
        viewModel.onEvent(TrainingStatsEvent.Reload)
        onStopOrDispose {}
    }
    TrainingStatsContent(state, viewModel::onEvent, modifier, scroll)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TrainingStatsContent(
    state: TrainingStatsUiState,
    onEvent: (TrainingStatsEvent) -> Unit,
    modifier: Modifier = Modifier,
    scroll: ScrollState = rememberScrollState(),
) {
    Scaffold(
        modifier = modifier.testTag("training-stats-screen"),
        containerColor = KhepriTheme.colors.background,
        contentColor = KhepriTheme.colors.foreground,
        topBar = {
            TopAppBar(
                title = {
                    ShrinkingText(
                        stringResource(R.string.training_stats),
                        style = LocalTextStyle.current,
                        fontWeight = null,
                    )
                },
                colors = sectionTopBarColors(),
            )
        },
    ) { padding ->
        StatsPage(
            refreshing = state.pulling,
            onRefresh = { onEvent(TrainingStatsEvent.Refresh) },
            unavailable = state.isUnavailable,
            refreshError = state.refreshError,
            scroll = scroll,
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
