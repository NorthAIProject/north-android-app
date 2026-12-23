package com.fernandocorreia.khepri.feature.training.ui.root

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.ScreenAsk
import com.fernandocorreia.khepri.core.navigation.tour.TourStep
import com.fernandocorreia.khepri.core.navigation.tour.tourAnchor
import com.fernandocorreia.khepri.core.navigation.ui.ConsumeAsks
import com.fernandocorreia.khepri.core.navigation.ui.FloatClearance
import com.fernandocorreia.khepri.core.ui.ErrorState
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.LocalReduceMotion
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.ShrinkingText
import com.fernandocorreia.khepri.core.ui.StalenessLine
import com.fernandocorreia.khepri.core.ui.sectionTopBarColors
import com.fernandocorreia.khepri.feature.training.domain.model.Plan
import com.fernandocorreia.khepri.feature.training.domain.model.PlanDay
import com.fernandocorreia.khepri.feature.training.domain.model.Training
import com.fernandocorreia.khepri.feature.training.ui.components.NoticeLine
import java.time.LocalTime
import kotlinx.coroutines.launch

/**
 * The Training tab's root: this week's sessions, then the plan being followed day by day, each marked done this week or
 * next as the server counts them.
 */
@Composable
fun TrainingScreen(viewModel: TrainingViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val reduceMotion = LocalReduceMotion.current
    // The tab tapped again: back to the top, and reloaded.
    ConsumeAsks(pick = { (it as? ScreenAsk.ReloadRoot)?.takeIf { ask -> ask.tab == AppTab.Training } }) {
        viewModel.onEvent(TrainingEvent.Reload)
        scope.launch { if (reduceMotion) scroll.scrollTo(0) else scroll.animateScrollTo(0) }
    }
    ConsumeAsks(pick = { it as? ScreenAsk.NextWorkout }) { viewModel.onEvent(TrainingEvent.OpenNext(it.start)) }
    LifecycleStartEffect(viewModel) {
        viewModel.onEvent(TrainingEvent.Reload)
        onStopOrDispose { viewModel.onEvent(TrainingEvent.Left) }
    }
    TrainingContent(state, viewModel::onEvent, modifier, scroll)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TrainingContent(
    state: TrainingUiState,
    onEvent: (TrainingEvent) -> Unit,
    modifier: Modifier = Modifier,
    scroll: ScrollState = rememberScrollState(),
) {
    val training = state.training
    Scaffold(
        modifier = modifier.testTag("training-root"),
        containerColor = KhepriTheme.colors.background,
        contentColor = KhepriTheme.colors.foreground,
        topBar = {
            TopAppBar(
                title = {
                    ShrinkingText(stringResource(R.string.training), style = LocalTextStyle.current, fontWeight = null)
                },
                actions = {
                    TrainingMenu((training as? Loadable.Content)?.value?.otherPlans.orEmpty(), onEvent)
                },
                colors = sectionTopBarColors(),
            )
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (training) {
                Loadable.Loading ->
                    CircularProgressIndicator(
                        Modifier.align(Alignment.Center).testTag("training-loading"),
                        color = KhepriTheme.colors.signal,
                    )
                is Loadable.Failed ->
                    ErrorState(
                        training.error,
                        onRetry = { onEvent(TrainingEvent.Refresh) },
                        title = stringResource(R.string.training_did_not_load),
                    )
                is Loadable.Content ->
                    PullToRefreshBox(
                        isRefreshing = training.refreshing,
                        onRefresh = { onEvent(TrainingEvent.Refresh) },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Column(
                            Modifier.fillMaxSize()
                                .testTag("training-scroll")
                                .verticalScroll(scroll)
                                .padding(horizontal = KhepriTheme.spacing.lg)
                                .padding(top = KhepriTheme.spacing.sm, bottom = FloatClearance),
                            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xl),
                        ) {
                            state.stale?.let { StalenessLine(it) }
                            training.value.notice?.let { NoticeLine(it) }
                            val plan: Plan? = training.value.plan
                            if (plan == null) NoPlan(onEvent) else PlanOverview(plan, training.value, onEvent)
                        }
                    }
            }
        }
    }
}

@Composable
private fun NoPlan(onEvent: (TrainingEvent) -> Unit) {
    Column(
        Modifier.padding(vertical = KhepriTheme.spacing.xxl, horizontal = KhepriTheme.spacing.lg)
            .testTag("training-empty")
            .tourAnchor(TourStep.Training),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painterResource(R.drawable.ic_fitness),
            contentDescription = null,
            tint = KhepriTheme.colors.mutedForeground,
            modifier = Modifier.size(48.dp),
        )
        Text(
            stringResource(R.string.no_plan_yet),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.tell_your_coach_what_youre_training_for),
            style = MaterialTheme.typography.bodyMedium,
            color = KhepriTheme.colors.mutedForeground,
            textAlign = TextAlign.Center,
        )
        ProminentButton(
            stringResource(R.string.create_a_plan),
            onClick = { onEvent(TrainingEvent.NewPlan) },
            modifier = Modifier.testTag("create-a-plan"),
        )
        TextButton(onClick = { onEvent(TrainingEvent.ImportPlan) }, modifier = Modifier.testTag("import-a-plan")) {
            Text(stringResource(R.string.import_a_plan))
        }
    }
}

@Preview
@Composable
private fun TrainingPreview() {
    val days =
        listOf(
            PlanDay("Monday", "Lower body", emptyList(), completedThisWeek = true),
            PlanDay("Thursday", "Upper body", emptyList(), isNext = true, startTime = LocalTime.of(18, 0)),
        )
    val plan =
        Plan("1", "Strength", "Two full days leave room to recover.", weeksTotal = 8, days, problems = emptyList())
    KhepriTheme { TrainingContent(TrainingUiState(Loadable.Content(Training(plan))), onEvent = {}) }
}

@Preview
@Composable
private fun NoPlanPreview() {
    KhepriTheme { TrainingContent(TrainingUiState(Loadable.Content(Training(plan = null))), onEvent = {}) }
}

@Preview
@Composable
private fun TrainingFailedPreview() {
    KhepriTheme {
        TrainingContent(TrainingUiState(Loadable.Failed(AppError.Network(interrupted = false))), onEvent = {})
    }
}

@Preview
@Composable
private fun TrainingLoadingPreview() {
    KhepriTheme { TrainingContent(TrainingUiState(), onEvent = {}) }
}
