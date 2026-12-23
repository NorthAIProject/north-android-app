package com.fernandocorreia.khepri.feature.workout.ui.session

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.ScreenAsk
import com.fernandocorreia.khepri.core.navigation.ui.ConsumeAsks
import com.fernandocorreia.khepri.core.ui.ErrorState
import com.fernandocorreia.khepri.core.ui.Haptic
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionTopBar
import com.fernandocorreia.khepri.core.ui.ShrinkingText
import com.fernandocorreia.khepri.core.ui.perform
import com.fernandocorreia.khepri.core.ui.sectionTopBarColors
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import com.fernandocorreia.khepri.feature.workout.domain.model.WorkoutPhase
import com.fernandocorreia.khepri.feature.workout.ui.R as WorkoutR
import com.fernandocorreia.khepri.feature.workout.ui.summary.WorkoutSummary

/**
 * The workout, full screen: the exercise moving, the set in hand, one big button, and rest counted down between sets.
 */
@Composable
fun WorkoutScreen(viewModel: WorkoutViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val times by viewModel.times.collectAsStateWithLifecycle()
    // Before Shown: an ask that came with the screen is taken first, and without one there may be nothing to show.
    ConsumeAsks(pick = { it as? ScreenAsk.BeginWorkout }) { viewModel.onEvent(WorkoutEvent.Begin(it)) }
    LaunchedEffect(viewModel) { viewModel.onEvent(WorkoutEvent.Shown) }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onEvent(WorkoutEvent.Foreground) }
    Haptics(state.workout)
    WorkoutContent(state, { times }, viewModel::onEvent, modifier)
}

@Composable
internal fun WorkoutContent(
    state: WorkoutUiState,
    times: () -> WorkoutTimes,
    onEvent: (WorkoutEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val workout = state.workout
    when {
        workout == null -> Opening(state, onEvent, modifier)
        workout.phase is WorkoutPhase.Finished -> {
            BackHandler { onEvent(WorkoutEvent.Close) }
            WorkoutSummary(workout, state.recap, state.imperial, onEvent, modifier)
        }
        else -> UnderWay(state, workout, times, onEvent, modifier)
    }
}

@Composable
private fun Opening(state: WorkoutUiState, onEvent: (WorkoutEvent) -> Unit, modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier,
        topBar = { SectionTopBar(stringResource(R.string.workout), onBack = { onEvent(WorkoutEvent.Close) }) },
        containerColor = KhepriTheme.colors.background,
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
            if (state.error == null) CircularProgressIndicator(Modifier.testTag("workout-opening"))
            else ErrorState(state.error, onRetry = { onEvent(WorkoutEvent.Retry) })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UnderWay(
    state: WorkoutUiState,
    workout: Workout,
    times: () -> WorkoutTimes,
    onEvent: (WorkoutEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    var asksEnd by rememberSaveable { mutableStateOf(false) }
    BackHandler { asksEnd = true }
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    ShrinkingText(workout.day.title(), style = LocalTextStyle.current, fontWeight = null)
                },
                navigationIcon = {
                    TextButton({ asksEnd = true }, Modifier.testTag("workout-end")) {
                        Text(stringResource(R.string.end), color = KhepriTheme.colors.signal)
                    }
                },
                actions = { PauseButton(workout.isPaused, { onEvent(WorkoutEvent.PauseOrResume) }) },
                colors = sectionTopBarColors(),
            )
        },
        containerColor = KhepriTheme.colors.background,
    ) { padding ->
        InProgress(state, workout, times, onEvent, Modifier.padding(padding))
    }
    if (asksEnd) {
        EndDialog(
            workout,
            onDismiss = { asksEnd = false },
            onEvent = {
                asksEnd = false
                onEvent(it)
            },
        )
    }
}

@Composable
private fun PauseButton(isPaused: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick, modifier.testTag("workout-pause")) {
        Icon(
            painterResource(if (isPaused) WorkoutR.drawable.ic_play else WorkoutR.drawable.ic_pause),
            stringResource(if (isPaused) R.string.resume else R.string.pause),
        )
    }
}

/** One for a set done, and a heavy one when the rest is over: the phone is often face down on the bench. */
@Composable
private fun Haptics(workout: Workout?) {
    val view = LocalView.current
    var before by remember { mutableStateOf(workout) }
    LaunchedEffect(workout) {
        val last = before
        before = workout
        if (last == null || workout == null || last.startedAt != workout.startedAt) return@LaunchedEffect
        when {
            workout.completedSets > last.completedSets -> view.perform(Haptic.Success)
            last.restEndsAt != null && workout.restEndsAt == null -> view.perform(Haptic.Heavy)
        }
    }
}
