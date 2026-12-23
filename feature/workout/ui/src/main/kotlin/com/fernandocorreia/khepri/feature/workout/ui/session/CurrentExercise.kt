package com.fernandocorreia.khepri.feature.workout.ui.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.ExerciseArtwork
import com.fernandocorreia.khepri.core.model.WorkoutExercise
import com.fernandocorreia.khepri.core.ui.ExerciseArt
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.isLargeText
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout

/** The exercise in hand: its drawing, the prescription and a cue. Still while resting: motion is for the set. */
@Composable
internal fun CurrentExercise(
    exercise: WorkoutExercise,
    workout: Workout,
    art: ExerciseArtwork?,
    onHowTo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isResting = workout.restEndsAt != null
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        ExerciseArt(art, Modifier.size(if (isLargeText()) SMALL_ART_SIZE else ART_SIZE), playing = !isResting)
        Row(
            Modifier.padding(top = KhepriTheme.spacing.md),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                exercise.name,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f, fill = false).semantics { heading() }.testTag("workout-exercise"),
            )
            if (exercise.catalogSlug != null) {
                IconButton(onHowTo, Modifier.testTag("workout-how-to")) {
                    Icon(
                        painterResource(R.drawable.ic_info),
                        stringResource(R.string.how_to),
                        tint = KhepriTheme.colors.signal,
                    )
                }
            }
        }
        Text(
            setLine(exercise, workout.setNumber, isResting),
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = TABULAR),
            color = KhepriTheme.colors.mutedForeground,
            textAlign = TextAlign.Center,
            // Read out when a rest is over or a set is done: with the screen not looked at, nothing else says so.
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("workout-set"),
        )
        exercise.formCues
            ?.takeIf { it.isNotBlank() }
            ?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = KhepriTheme.colors.mutedForeground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = KhepriTheme.spacing.sm),
                )
            }
    }
}

/** An imported plan can leave the reps out. */
@Composable
private fun setLine(exercise: WorkoutExercise, setNumber: Int, isResting: Boolean): String =
    when {
        exercise.reps.isBlank() && isResting ->
            stringResource(R.string.workout_up_next_set_x_of_x, setNumber, exercise.sets)
        exercise.reps.isBlank() -> stringResource(R.string.workout_set_x_of_x, setNumber, exercise.sets)
        isResting -> stringResource(R.string.up_next_set_x_of_x_x_reps, setNumber, exercise.sets, exercise.reps)
        else -> stringResource(R.string.set_x_of_x_x_reps, setNumber, exercise.sets, exercise.reps)
    }

private val ART_SIZE = 200.dp

/** Large text needs the room, or what to press falls off the screen. */
private val SMALL_ART_SIZE = 112.dp
