package com.fernandocorreia.khepri.feature.training.ui.day

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.fernandocorreia.khepri.core.navigation.ScreenAsk
import com.fernandocorreia.khepri.core.navigation.ui.ConsumeAsks
import com.fernandocorreia.khepri.core.ui.ErrorState
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionTopBar
import com.fernandocorreia.khepri.core.ui.SwitchRow
import com.fernandocorreia.khepri.core.ui.TimeDialog
import com.fernandocorreia.khepri.core.ui.TimeRow
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.feature.training.domain.model.PlanDay
import com.fernandocorreia.khepri.feature.training.domain.model.PlanExercise
import com.fernandocorreia.khepri.feature.training.ui.R as TrainingR
import com.fernandocorreia.khepri.feature.training.ui.components.NoticeLine
import com.fernandocorreia.khepri.feature.training.ui.components.weekdayName
import java.time.LocalTime

/** One training day: when it starts, and its exercises to train, reorder, swap, adjust or remove. */
@Composable
fun DayScreen(viewModel: DayViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ConsumeAsks(pick = { it as? ScreenAsk.StartWorkout }) { viewModel.onEvent(DayEvent.StartWhenReady) }
    LifecycleStartEffect(viewModel) {
        viewModel.onEvent(DayEvent.Reload)
        onStopOrDispose { viewModel.onEvent(DayEvent.Left) }
    }
    DayContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun DayContent(state: DayUiState, onEvent: (DayEvent) -> Unit, modifier: Modifier = Modifier) {
    val page = state.page
    Scaffold(
        modifier = modifier.testTag("training-day"),
        containerColor = KhepriTheme.colors.background,
        contentColor = KhepriTheme.colors.foreground,
        topBar = {
            val weekday = (page as? DayPage.Content)?.weekday
            SectionTopBar(weekday?.let { weekdayName(it, appLocale()) }.orEmpty(), { onEvent(DayEvent.Back) })
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (page) {
                DayPage.Loading ->
                    CircularProgressIndicator(
                        Modifier.align(Alignment.Center).testTag("day-loading"),
                        color = KhepriTheme.colors.signal,
                    )
                is DayPage.Failed ->
                    ErrorState(
                        page.error,
                        onRetry = { onEvent(DayEvent.Retry) },
                        title = stringResource(R.string.training_did_not_load),
                    )
                DayPage.Gone -> Gone()
                is DayPage.Content -> Day(state, page, onEvent)
            }
            if (state.isEditing) Saving(Modifier.align(Alignment.Center))
        }
    }
}

@Composable
private fun Day(state: DayUiState, page: DayPage.Content, onEvent: (DayEvent) -> Unit) {
    Column(
        Modifier.fillMaxSize()
            .testTag("day-scroll")
            .verticalScroll(rememberScrollState())
            .padding(horizontal = KhepriTheme.spacing.lg)
            .padding(top = KhepriTheme.spacing.sm, bottom = KhepriTheme.spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xl),
    ) {
        state.notice?.let { NoticeLine(it) }
        ProminentButton(
            stringResource(R.string.start_workout),
            onClick = { onEvent(DayEvent.StartWorkout) },
            enabled = page.day.exercises.isNotEmpty(),
            modifier = Modifier.testTag("start-workout"),
        )
        page.week?.let { InWeekSection(it, onEvent) }
        if (page.isFollowed) StartTime(page, state.reminderLead, !state.isEditing, onEvent)
        Exercises(state, page, onEvent)
    }
}

@Composable
private fun InWeekSection(week: InWeek, onEvent: (DayEvent) -> Unit) {
    when (week) {
        InWeek.Completed ->
            GroupedSection {
                GroupedRow(Modifier.testTag("day-completed")) {
                    Icon(
                        painterResource(R.drawable.ic_check_circle),
                        contentDescription = null,
                        tint = KhepriTheme.colors.signal,
                        modifier = Modifier.size(24.dp),
                    )
                    Text(stringResource(R.string.completed), style = MaterialTheme.typography.bodyLarge)
                }
            }
        is InWeek.Open ->
            GroupedSection(footer = stringResource(R.string.already_trained_this_mark_it_done)) {
                NavigationRow(
                    stringResource(R.string.mark_as_done),
                    onClick = { onEvent(DayEvent.MarkDone) },
                    modifier = Modifier.testTag("mark-done"),
                    icon = painterResource(R.drawable.ic_check_circle),
                    chevron = false,
                    tint = KhepriTheme.colors.signal,
                )
            }
    }
}

@Composable
private fun StartTime(page: DayPage.Content, lead: Int?, enabled: Boolean, onEvent: (DayEvent) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val time = page.day.startTime
    GroupedSection(footer = lead?.let { reminderText(it, isTimed = time != null) }) {
        SwitchRow(
            stringResource(R.string.set_a_start_time),
            checked = time != null,
            onCheckedChange = { on -> onEvent(DayEvent.StartAt(page.usualStart.takeIf { on })) },
            enabled = enabled,
            modifier = Modifier.testTag("start-time"),
        )
        if (time != null) {
            TimeRow(
                stringResource(R.string.starts_at),
                time,
                onOpen = { picking = true },
                "starts-at",
                enabled = enabled,
            )
        }
    }
    if (picking && time != null) {
        TimeDialog(
            stringResource(R.string.starts_at),
            time,
            onDismiss = { picking = false },
            onPick = { picked ->
                picking = false
                if (picked != time) onEvent(DayEvent.StartAt(picked))
            },
        )
    }
}

/** What a start time brings. iOS promises it with reminders or notifications off too; this says nothing then. */
@Composable
private fun reminderText(lead: Int, isTimed: Boolean): String =
    when {
        !isTimed -> stringResource(R.string.with_a_start_time_your_phone_reminds)
        lead == 0 -> stringResource(R.string.youll_get_a_reminder_at_the_start_time)
        else -> stringResource(R.string.youll_get_a_reminder_x_minutes_before, lead)
    }

@Composable
private fun Exercises(state: DayUiState, page: DayPage.Content, onEvent: (DayEvent) -> Unit) {
    val exercises = page.day.exercises
    GroupedSection(
        header = stringResource(R.string.exercises),
        footer =
            if (page.isFollowed) stringResource(R.string.swipe_to_swap_or_remove_touch_and_hold)
            else stringResource(R.string.from_x_follow_that_plan_to_edit_its, page.planName),
    ) {
        exercises.forEachIndexed { index, exercise ->
            val slug = exercise.catalogSlug
            ExerciseRow(
                exercise = exercise,
                art = slug?.let(state.art::get),
                edits =
                    if (page.isFollowed) RowEdits(index, isLast = index == exercises.lastIndex, !state.isEditing)
                    else null,
                onEvent = onEvent,
                modifier = Modifier.testTag("exercise-$index"),
            )
        }
        if (page.isFollowed) {
            NavigationRow(
                stringResource(R.string.add_exercise),
                onClick = { onEvent(DayEvent.Add) },
                modifier = Modifier.testTag("add-exercise"),
                icon = painterResource(R.drawable.ic_add),
                chevron = false,
                tint = KhepriTheme.colors.signal,
                enabled = !state.isEditing,
            )
        }
    }
}

@Composable
private fun Saving(modifier: Modifier = Modifier) {
    Surface(
        modifier.testTag("day-saving"),
        shape = MaterialTheme.shapes.medium,
        color = KhepriTheme.colors.card,
        shadowElevation = 4.dp,
    ) {
        CircularProgressIndicator(Modifier.padding(KhepriTheme.spacing.lg), color = KhepriTheme.colors.signal)
    }
}

@Composable
private fun Gone() {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(KhepriTheme.spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painterResource(TrainingR.drawable.ic_calendar),
            contentDescription = null,
            tint = KhepriTheme.colors.mutedForeground,
            modifier = Modifier.size(48.dp),
        )
        Text(
            stringResource(R.string.this_day_is_no_longer_in_the_plan),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("day-gone"),
        )
    }
}

@Preview
@Composable
private fun DayPreview() {
    val day =
        PlanDay(
            "Monday",
            "Lower body",
            listOf(
                PlanExercise("Goblet squat", sets = 3, reps = "8-12", restSeconds = 90, load = "20 kg"),
                PlanExercise("Hip thrust", sets = 3, reps = "", restSeconds = 0, formCues = "Ribs down."),
            ),
            startTime = LocalTime.of(18, 0),
        )
    val page = DayPage.Content("1", "Strength", "Monday", day, isFollowed = true, LocalTime.of(18, 0), InWeek.Completed)
    KhepriTheme { DayContent(DayUiState(page), onEvent = {}) }
}
