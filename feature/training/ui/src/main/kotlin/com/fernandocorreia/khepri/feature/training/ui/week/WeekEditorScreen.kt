package com.fernandocorreia.khepri.feature.training.ui.week

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.navigation.ui.HoldSheet
import com.fernandocorreia.khepri.core.ui.ErrorState
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.MenuRow
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.Segment
import com.fernandocorreia.khepri.core.ui.Segments
import com.fernandocorreia.khepri.core.ui.StepperRow
import com.fernandocorreia.khepri.core.ui.description
import com.fernandocorreia.khepri.feature.training.domain.model.PlanSummary
import com.fernandocorreia.khepri.feature.training.domain.model.Week
import com.fernandocorreia.khepri.feature.training.ui.components.SaveButton
import com.fernandocorreia.khepri.feature.training.ui.components.SheetHeader
import com.fernandocorreia.khepri.feature.training.ui.components.WeekdayChips

/** Changes which days a week trains, and what each one is. */
@Composable
fun WeekEditorScreen(viewModel: WeekEditorViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HoldSheet(state.saving)
    WeekEditorContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun WeekEditorContent(
    state: WeekEditorUiState,
    onEvent: (WeekEditorEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().testTag("week-editor")) {
        SheetHeader(
            stringResource(if (state.next) R.string.next_week else R.string.this_week_2),
            onCancel = { onEvent(WeekEditorEvent.Cancel) },
            canCancel = !state.saving,
            confirm = {
                if (state.saving) {
                    CircularProgressIndicator(Modifier.padding(12.dp).size(24.dp), color = KhepriTheme.colors.signal)
                } else {
                    SaveButton({ onEvent(WeekEditorEvent.Save) }, enabled = state.canSave)
                }
            },
        )
        Segments(
            listOf(
                Segment(false, stringResource(R.string.this_week_2), "week-this"),
                Segment(true, stringResource(R.string.next_week), "week-next"),
            ),
            selected = state.next,
            onSelect = { onEvent(WeekEditorEvent.ShowWeek(it)) },
            modifier = Modifier.padding(horizontal = KhepriTheme.spacing.lg, vertical = KhepriTheme.spacing.sm),
        )
        val week = state.week
        val error = state.error?.takeUnless { it is AppError.SignedOut }
        when {
            week != null ->
                Editor(
                    state,
                    week,
                    onEvent,
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(KhepriTheme.spacing.lg),
                )
            error != null -> ErrorState(error, onRetry = { onEvent(WeekEditorEvent.Retry) })
            else -> Loading()
        }
    }
}

@Composable
private fun Loading() {
    Box(Modifier.fillMaxWidth().padding(KhepriTheme.spacing.xxl), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.testTag("week-loading"), color = KhepriTheme.colors.signal)
    }
}

@Composable
private fun Editor(
    state: WeekEditorUiState,
    week: Week,
    onEvent: (WeekEditorEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    var openMenu by remember { mutableStateOf<String?>(null) }
    val send = { event: WeekEditorEvent ->
        openMenu = null
        onEvent(event)
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xl)) {
        val days = stringResource(R.string.days_2)
        GroupedSection(header = days, footer = stringResource(R.string.changing_the_number_of_days_suggests)) {
            StepperRow(
                if (state.count == 0) stringResource(R.string.rest_week) else "$days: ${state.count}",
                state.count,
                0..DAYS_IN_A_WEEK,
                onChange = { onEvent(WeekEditorEvent.Count(it)) },
                tag = "week-count",
            )
            GroupedRow {
                WeekdayChips(state.weekdays, { onEvent(WeekEditorEvent.Toggle(it)) }, locked = state.trained)
            }
        }
        if (state.plans.size > 1) {
            SessionsFrom(state, openMenu == SOURCE, { openMenu = SOURCE.takeIf { _ -> it } }, send)
        }
        if (week.sessions.isNotEmpty()) {
            GroupedSection(header = stringResource(R.string.sessions)) {
                week.sessions.forEach { session ->
                    PlannedSession(
                        session,
                        state.pinned[session.weekday],
                        state.plans,
                        open = openMenu == session.weekday,
                        onOpen = { openMenu = session.weekday.takeIf { _ -> it } },
                        onPick = { send(WeekEditorEvent.Pin(session.weekday, it)) },
                    )
                }
            }
        }
        state.error?.takeUnless { it is AppError.SignedOut }?.let { ErrorLine(it) }
        if (week.custom) {
            GroupedSection {
                NavigationRow(
                    stringResource(R.string.back_to_your_usual_week),
                    onClick = { onEvent(WeekEditorEvent.UsualWeek) },
                    chevron = false,
                    tint = KhepriTheme.colors.destructive,
                    enabled = !state.saving,
                    modifier = Modifier.testTag("usual-week"),
                )
            }
        }
    }
}

@Composable
private fun SessionsFrom(
    state: WeekEditorUiState,
    open: Boolean,
    onOpen: (Boolean) -> Unit,
    onEvent: (WeekEditorEvent) -> Unit,
) {
    GroupedSection(header = stringResource(R.string.sessions_from)) {
        MenuRow(
            stringResource(R.string.plan),
            state.plans.firstOrNull { it.id == state.sourceId }?.name.orEmpty(),
            state.plans.map { it.id to it.name },
            state.sourceId,
            open,
            onOpen = { onOpen(true) },
            onDismiss = { onOpen(false) },
            onPick = { onEvent(WeekEditorEvent.Source(it)) },
            tag = "week-source",
        )
        state.matching.forEach { plan ->
            NavigationRow(
                stringResource(R.string.use_x_built_for_x_days, plan.name, plan.days.size),
                onClick = { onEvent(WeekEditorEvent.UseMatching(plan)) },
                chevron = false,
                tint = KhepriTheme.colors.signal,
                modifier = Modifier.testTag("week-matching"),
            )
        }
    }
}

@Composable
private fun ErrorLine(error: AppError) {
    Text(
        error.description(),
        style = MaterialTheme.typography.bodyMedium,
        color = KhepriTheme.colors.destructive,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("week-error"),
    )
}

private const val SOURCE = "source"
private const val DAYS_IN_A_WEEK = 7

@Preview
@Composable
private fun WeekEditorPreview() {
    val state =
        WeekEditorUiState(
            plans = listOf(PlanSummary("1", "Strength", emptyList()), PlanSummary("2", "Running", emptyList())),
            sourceId = "1",
            weekdays = setOf("Monday", "Thursday"),
            count = 2,
            week = Week(custom = true, sessions = emptyList()),
            asking = false,
        )
    KhepriTheme { WeekEditorContent(state, onEvent = {}) }
}

@Preview
@Composable
private fun WeekEditorFailedPreview() {
    val state = WeekEditorUiState(asking = false, error = AppError.Network(interrupted = false))
    KhepriTheme { WeekEditorContent(state, onEvent = {}) }
}
