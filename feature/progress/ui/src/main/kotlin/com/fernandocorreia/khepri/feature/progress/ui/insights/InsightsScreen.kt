package com.fernandocorreia.khepri.feature.progress.ui.insights

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.ScreenAsk
import com.fernandocorreia.khepri.core.navigation.ui.ConsumeAsks
import com.fernandocorreia.khepri.core.ui.ChoiceMenu
import com.fernandocorreia.khepri.core.ui.LocalReduceMotion
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.ShrinkingText
import com.fernandocorreia.khepri.core.ui.sectionTopBarColors
import com.fernandocorreia.khepri.feature.progress.ui.R as ProgressR
import com.fernandocorreia.khepri.feature.progress.ui.components.BlockPage
import com.fernandocorreia.khepri.feature.progress.ui.components.InlineIcon
import kotlinx.coroutines.launch

/**
 * iOS `InsightsScreen`, the Progress tab's root: how each part of life is going over a window, the few numbers worth
 * watching, and what the phone's health data says. Reloads on appear, on pull, when the tab is picked again and after a
 * write that moves it.
 */
@Composable
fun InsightsScreen(modifier: Modifier = Modifier, viewModel: InsightsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val reduceMotion = LocalReduceMotion.current
    ConsumeAsks(pick = { (it as? ScreenAsk.ReloadRoot)?.takeIf { ask -> ask.tab == AppTab.Progress } }) {
        viewModel.onEvent(InsightsEvent.Reload)
        scope.launch { if (reduceMotion) scroll.scrollTo(0) else scroll.animateScrollTo(0) }
    }
    LifecycleStartEffect(viewModel) {
        viewModel.onEvent(InsightsEvent.Reload)
        onStopOrDispose {}
    }
    InsightsContent(state, viewModel::onEvent, modifier, scroll)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InsightsContent(
    state: InsightsUiState,
    onEvent: (InsightsEvent) -> Unit,
    modifier: Modifier = Modifier,
    scroll: ScrollState = rememberScrollState(),
) {
    Scaffold(
        modifier = modifier.testTag("insights-screen"),
        containerColor = KhepriTheme.colors.background,
        contentColor = KhepriTheme.colors.foreground,
        topBar = {
            TopAppBar(
                title = {
                    ShrinkingText(stringResource(R.string.progress), style = LocalTextStyle.current, fontWeight = null)
                },
                actions = { if (state.windows.isNotEmpty()) RangeMenu(state, onEvent) },
                colors = sectionTopBarColors(),
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            if (state.isSwitching) {
                LinearProgressIndicator(
                    Modifier.fillMaxWidth().testTag("insights-switching"),
                    color = KhepriTheme.colors.signal,
                    trackColor = KhepriTheme.colors.border,
                )
            }
            BlockPage(
                state.summary,
                refreshing = state.pulling,
                onRefresh = { onEvent(InsightsEvent.Refresh) },
                onRetry = { onEvent(InsightsEvent.RetrySummary) },
                tag = "insights",
                scroll = scroll,
                failedTitle = stringResource(R.string.progress_did_not_load),
            ) { summary ->
                val open = { route: Route -> onEvent(InsightsEvent.Open(route)) }
                val openMetric = { key: String -> open(Route.InsightMetric(key, state.range)) }
                OnTrack(summary)
                state.recovery?.let { RecoverySection(it, openMetric) }
                AreasSection(summary.scores, state.range, open)
                PinnedSection(summary.pinned, openMetric)
                HealthSection(state.health, onRetry = { onEvent(InsightsEvent.RetryHealth) }, openMetric)
                Highlights(summary.highlights)
                MoreSection(state.range, open)
            }
        }
    }
}

/** The window every area is judged over, and the others to pick. */
@Composable
private fun RangeMenu(state: InsightsUiState, onEvent: (InsightsEvent) -> Unit) {
    val picked = state.windows.firstOrNull { it.key == state.range }?.label.orEmpty()
    val name = stringResource(R.string.range)
    Box(contentAlignment = Alignment.CenterEnd) {
        TextButton(
            onClick = { onEvent(InsightsEvent.Choose(open = true)) },
            modifier =
                Modifier.testTag("insights-range").semantics {
                    role = Role.DropdownList
                    contentDescription = name
                    stateDescription = picked
                },
        ) {
            ShrinkingText(
                picked,
                style = MaterialTheme.typography.labelLarge,
                color = KhepriTheme.colors.signal,
                fontWeight = null,
            )
            InlineIcon(ProgressR.drawable.ic_expand_more, tint = KhepriTheme.colors.signal)
        }
        ChoiceMenu(
            open = state.isChoosing,
            options = state.windows.map { it.key to it.label },
            chosen = state.range,
            onDismiss = { onEvent(InsightsEvent.Choose(open = false)) },
            onPick = { onEvent(InsightsEvent.PickRange(it)) },
            tag = "insights-range",
        )
    }
}
