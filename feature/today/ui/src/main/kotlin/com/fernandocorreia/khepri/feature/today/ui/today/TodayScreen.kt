package com.fernandocorreia.khepri.feature.today.ui.today

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.common.FitnessReading
import com.fernandocorreia.khepri.core.designsystem.component.khepriWash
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
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.calendarWeek
import com.fernandocorreia.khepri.core.ui.fitness.FitnessWeekCard
import com.fernandocorreia.khepri.feature.today.domain.model.Hydration
import com.fernandocorreia.khepri.feature.today.domain.model.SleepSummary
import com.fernandocorreia.khepri.feature.today.domain.model.Today
import com.fernandocorreia.khepri.feature.today.ui.components.DateToolbar
import com.fernandocorreia.khepri.feature.today.ui.components.GoalsCard
import com.fernandocorreia.khepri.feature.today.ui.components.NextStepCard
import com.fernandocorreia.khepri.feature.today.ui.components.StalenessLine
import com.fernandocorreia.khepri.feature.today.ui.components.StatGrid
import com.fernandocorreia.khepri.feature.today.ui.components.TodayHeader
import com.fernandocorreia.khepri.feature.today.ui.components.YourWeekCard
import com.fernandocorreia.khepri.feature.today.ui.myday.MyDaySection
import com.fernandocorreia.khepri.feature.today.ui.nudges.NudgesBell
import java.time.LocalDate
import kotlinx.coroutines.launch

/**
 * The Today tab's root: Today's column with My Day under it. Refreshes on appear, on pull, when the app returns to the
 * foreground, when the tab is picked again and after any write, as iOS.
 */
@Composable
fun TodayScreen(
    modifier: Modifier = Modifier,
    viewModel: TodayViewModel = hiltViewModel(),
    bell: @Composable () -> Unit = { NudgesBell() },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val reduceMotion = LocalReduceMotion.current
    // The tab tapped again: back to the top, as Android tabs do, and reloaded.
    ConsumeAsks(pick = { (it as? ScreenAsk.ReloadRoot)?.takeIf { ask -> ask.tab == AppTab.Today } }) {
        viewModel.onEvent(TodayEvent.Reload)
        scope.launch { if (reduceMotion) scroll.scrollTo(0) else scroll.animateScrollTo(0) }
    }
    // Every start: back in the foreground, or back on the tab. A refresh already running is joined, not repeated.
    LifecycleStartEffect(viewModel) {
        viewModel.onEvent(TodayEvent.Reload)
        onStopOrDispose {}
    }
    TodayContent(state, viewModel::onEvent, modifier, scroll, bell)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayContent(
    state: TodayUiState,
    onEvent: (TodayEvent) -> Unit,
    modifier: Modifier = Modifier,
    scroll: ScrollState = rememberScrollState(),
    bell: @Composable () -> Unit = {},
) {
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Surface(
        modifier
            .fillMaxSize()
            .testTag("today-screen")
            .background(KhepriTheme.colors.background)
            .khepriWash(260.dp, reachesUp = statusBar),
        color = Color.Transparent,
        contentColor = KhepriTheme.colors.foreground,
    ) {
        Column {
            DateToolbar(
                date = state.date,
                isToday = state.isToday,
                onPrevious = { onEvent(TodayEvent.PreviousDay) },
                onNext = { onEvent(TodayEvent.NextDay) },
                onToday = { onEvent(TodayEvent.GoToToday) },
                onAdd = { onEvent(TodayEvent.OpenQuickAdd) },
                bell = bell,
            )
            when (val today = state.today) {
                Loadable.Loading ->
                    Box(Modifier.fillMaxSize().testTag("today-loading"), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = KhepriTheme.colors.signal)
                    }
                is Loadable.Failed -> ErrorState(today.error, onRetry = { onEvent(TodayEvent.Refresh) })
                is Loadable.Content ->
                    PullToRefreshBox(
                        isRefreshing = today.refreshing,
                        onRefresh = { onEvent(TodayEvent.Refresh) },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        TodayColumn(today.value, state, onEvent, scroll)
                    }
            }
        }
    }
}

@Composable
private fun TodayColumn(today: Today, state: TodayUiState, onEvent: (TodayEvent) -> Unit, scroll: ScrollState) {
    val spacing = KhepriTheme.spacing
    Column(
        Modifier.fillMaxSize()
            .testTag("today-scroll")
            .verticalScroll(scroll)
            .padding(horizontal = spacing.lg)
            .padding(top = spacing.sm, bottom = FloatClearance),
        verticalArrangement = Arrangement.spacedBy(spacing.lg),
    ) {
        state.stale?.let { StalenessLine(it, today = state.calendarDay) }
        TodayHeader(today.briefing, state.calendarDay)
        FirstWeekPart(state.cards, onEvent)
        // The tour lights up the next step, or the day's numbers when there is none, as iOS does.
        StatGrid(
            today,
            state.zone,
            onCheckIn = { onEvent(TodayEvent.OpenCheckIn) },
            modifier = if (today.nextStep == null) Modifier.tourAnchor(TourStep.Today) else Modifier,
        )
        today.nextStep?.let {
            NextStepCard(
                it,
                onAction = { onEvent(TodayEvent.OpenNextStep) },
                modifier = Modifier.tourAnchor(TourStep.Today),
            )
        }
        RecoveryPart(state.cards)
        CoachParts(state.cards, onEvent)
        state.week?.let { YourWeekCard(it, onOpen = { onEvent(TodayEvent.OpenRecap) }) }
        state.fitness?.let { FitnessWeekPart(it, state.calendarDay, onOpen = { onEvent(TodayEvent.OpenFitness) }) }
        MyDaySection(state.day, state.sheet, onEvent, trends = state.trends)
        GoalsCard(today.goals)
        NewsPart(state.cards)
    }
}

@Composable
private fun FitnessWeekPart(reading: FitnessReading, today: LocalDate, onOpen: () -> Unit) {
    val firstDay = calendarWeek(appLocale()).first()
    FitnessWeekCard(remember(reading, today, firstDay) { reading.week(today, firstDay) }, onOpen = onOpen)
}

@Preview
@Composable
private fun TodayContentPreview() {
    KhepriTheme {
        TodayContent(
            TodayUiState(
                today =
                    Loadable.Content(
                        Today(
                            briefing = "A steady day.",
                            streak = 3,
                            checkedInToday = false,
                            checkIn = null,
                            hydration = Hydration(500, 2_500, 20),
                            sleep = SleepSummary(logged = false, durationMinutes = 0, quality = null),
                            nextStep = null,
                        )
                    ),
                date = LocalDate.of(2026, 11, 26),
            ),
            onEvent = {},
        )
    }
}

/** Today has no empty state: the server always answers a Today, so loading, content and failed are all there is. */
@Preview
@Composable
private fun TodayLoadingPreview() {
    KhepriTheme { TodayContent(TodayUiState(date = LocalDate.of(2026, 11, 26)), onEvent = {}) }
}

@Preview
@Composable
private fun TodayFailedPreview() {
    KhepriTheme {
        TodayContent(
            TodayUiState(
                today = Loadable.Failed(AppError.Network(interrupted = false)),
                date = LocalDate.of(2026, 11, 26),
            ),
            onEvent = {},
        )
    }
}
