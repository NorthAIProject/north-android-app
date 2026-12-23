package com.fernandocorreia.khepri.feature.workout.ui.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.WorkoutDay
import com.fernandocorreia.khepri.core.model.WorkoutExercise
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.isLargeText
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import com.fernandocorreia.khepri.feature.workout.domain.model.WorkoutNotice
import java.time.Duration
import java.time.Instant

/** The exercise in hand over what to press, which stays under the thumb unless large text needs the room. */
@Composable
internal fun InProgress(
    state: WorkoutUiState,
    workout: Workout,
    times: () -> WorkoutTimes,
    onEvent: (WorkoutEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isInFlow = isLargeText()
    Column(modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = KhepriTheme.spacing.xl, vertical = KhepriTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xl),
        ) {
            workout.notice?.let { Notice(it) }
            Progress(workout, times)
            workout.current?.let { CurrentExercise(it, workout, state.art, { onEvent(WorkoutEvent.HowTo) }) }
            if (isInFlow) Controls(workout, times, onEvent)
            Next(workout)
            if (workout.loggedForCurrent.isNotEmpty()) LoggedSets(workout.loggedForCurrent, state.imperial)
        }
        if (!isInFlow) {
            Controls(
                workout,
                times,
                onEvent,
                Modifier.padding(horizontal = KhepriTheme.spacing.xl, vertical = KhepriTheme.spacing.md),
            )
        }
    }
}

@Composable
private fun Notice(notice: WorkoutNotice) {
    SurfaceCard(contentPadding = KhepriTheme.spacing.md) {
        Row(horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
            Icon(
                painterResource(R.drawable.ic_offline),
                contentDescription = null,
                tint = KhepriTheme.colors.mutedForeground,
                modifier = Modifier.size(20.dp),
            )
            Text(
                notice.text(),
                style = MaterialTheme.typography.bodySmall,
                color = KhepriTheme.colors.mutedForeground,
                modifier = Modifier.testTag("workout-notice"),
            )
        }
    }
}

@Composable
private fun Progress(workout: Workout, times: () -> WorkoutTimes) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Eyebrow(
            stringResource(R.string.exercise_x_of_x, workout.exerciseIndex + 1, workout.exercises.size),
            Modifier.weight(1f),
        )
        MovingTime(times)
    }
}

/** Read on its own, so only this text is drawn again each second. */
@Composable
private fun MovingTime(times: () -> WorkoutTimes) {
    val label = stringResource(R.string.workout_time)
    val time = times().moving.clock()
    Text(
        time,
        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = TABULAR),
        color = KhepriTheme.colors.mutedForeground,
        modifier = Modifier.semantics { contentDescription = "$label, $time" }.testTag("workout-time"),
    )
}

/** What comes after the set in hand; while resting the exercise itself says so. */
@Composable
private fun Next(workout: Workout) {
    val next = workout.next
    if (next == null || workout.restEndsAt != null) return
    val isSameExercise = workout.setNumber < (workout.current?.sets ?: 0)
    Text(
        if (isSameExercise) stringResource(R.string.next_set_x, workout.setNumber + 1)
        else stringResource(R.string.next_x, next.name),
        style = MaterialTheme.typography.bodyMedium,
        color = KhepriTheme.colors.mutedForeground,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Preview
@Composable
private fun InProgressPreview() {
    val day =
        WorkoutDay("Monday", "Full body", listOf(WorkoutExercise("Goblet squat", 3, "8-12", 90, "Chest up.", "squat")))
    val workout = Workout(day, Instant.EPOCH)
    KhepriTheme {
        InProgress(WorkoutUiState(workout), workout, { WorkoutTimes(Duration.ofSeconds(245)) }, onEvent = {})
    }
}
