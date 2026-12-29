package com.fernandocorreia.khepri.feature.workout.ui.summary

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.charts.BandBarChart
import com.fernandocorreia.khepri.core.charts.BandBarRow
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.wholeNumber
import com.fernandocorreia.khepri.feature.workout.domain.model.LiftMath
import com.fernandocorreia.khepri.feature.workout.domain.model.RecapExercise
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import com.fernandocorreia.khepri.feature.workout.domain.model.WorkoutRecap
import com.fernandocorreia.khepri.feature.workout.ui.components.setText
import com.fernandocorreia.khepri.feature.workout.ui.components.weightText
import com.fernandocorreia.khepri.feature.workout.ui.components.weightUnit
import com.fernandocorreia.khepri.feature.workout.ui.session.TABULAR
import kotlin.math.abs

/** The workout in a sentence, its volume against last time, then each exercise's best set and how its max moved. */
@Composable
internal fun RecapCard(sentence: String, recap: WorkoutRecap, imperial: Boolean, modifier: Modifier = Modifier) {
    SurfaceCard(modifier.testTag("workout-recap"), contentPadding = KhepriTheme.spacing.lg) {
        Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg)) {
            if (sentence.isNotEmpty()) Text(sentence, style = MaterialTheme.typography.bodyMedium)
            if (recap.hasVolume) Volume(recap, imperial)
            recap.exercises.forEach { ExerciseRow(it, imperial) }
        }
    }
}

/** A row an exercise, so every name reads in full; a tick marks last time's volume. */
@Composable
private fun Volume(recap: WorkoutRecap, imperial: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
        Text(
            stringResource(
                if (recap.hasComparison) R.string.volume_per_exercise_this_session_against
                else R.string.workout_volume_per_exercise
            ),
            style = MaterialTheme.typography.bodySmall,
            color = KhepriTheme.colors.mutedForeground,
        )
        BandBarChart(recap.exercises.filter { it.hasVolume }.map { volumeRow(it, imperial) })
        if (recap.hasComparison) Legend()
    }
}

@Composable
private fun volumeRow(exercise: RecapExercise, imperial: Boolean): BandBarRow {
    val now = volumeText(exercise.volumeKg, imperial)
    val before = exercise.previousVolumeKg?.let { volumeText(it, imperial) }
    val spoken =
        listOfNotNull(
            stringResource(R.string.x_x_7, exercise.name, now),
            before?.let { stringResource(R.string.last_time_x, it) },
        )
    return BandBarRow(
        label = exercise.name,
        value = exercise.volumeKg,
        valueText = now,
        description = spoken.joinToString(". "),
        previous = exercise.previousVolumeKg,
    )
}

@Composable
private fun volumeText(kg: Double, imperial: Boolean): String =
    stringResource(R.string.x_x_4, wholeNumber(LiftMath.shown(kg, imperial)), weightUnit(imperial))

/** What the bar and the tick are. Each row says both to TalkBack already. */
@Composable
private fun Legend() {
    FlowRow(
        Modifier.clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs),
    ) {
        Key(stringResource(R.string.this_session)) {
            Box(Modifier.size(16.dp, 6.dp).background(KhepriTheme.colors.train, RoundedCornerShape(3.dp)))
        }
        Key(stringResource(R.string.last_time)) {
            Box(Modifier.size(2.dp, 16.dp).background(KhepriTheme.colors.foreground))
        }
    }
}

@Composable
private fun Key(label: String, mark: @Composable () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        mark()
        Text(label, style = MaterialTheme.typography.bodySmall, color = KhepriTheme.colors.mutedForeground)
    }
}

@Composable
private fun ExerciseRow(exercise: RecapExercise, imperial: Boolean) {
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
    ) {
        Text(
            exercise.name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            val best = exercise.best
            Figure(
                if (best != null) setText(best.weightKg, best.reps, imperial)
                else pluralStringResource(R.plurals.x_sets, exercise.sets, exercise.sets)
            )
            exercise.estimatedMaxKg?.let { Figure(stringResource(R.string.est_x, weightText(it, imperial))) }
            exercise.changeKg?.let { Change(it, imperial) }
        }
    }
}

/** How the estimated max moved, unless it would read as nothing. */
@Composable
private fun Change(changeKg: Double, imperial: Boolean) {
    if (abs(changeKg) < NOTICEABLE_KG) return
    val sign = if (changeKg > 0) "+" else "−"
    Figure(
        sign + weightText(abs(changeKg), imperial),
        isGain = changeKg > 0,
    )
}

@Composable
private fun Figure(text: String, isGain: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = TABULAR),
        color = if (isGain) KhepriTheme.colors.trainText else KhepriTheme.colors.mutedForeground,
        textAlign = TextAlign.End,
    )
}

/** The phone's own sentence, for when the server's is not there: "40 minutes, 6 of 6 sets, 1,460 kg." */
@Composable
internal fun Workout.sentence(imperial: Boolean): String {
    val minutes = duration().plusSeconds(HALF_MINUTE).toMinutes().toInt()
    val parts =
        listOfNotNull(
            when (minutes) {
                0 -> null
                1 -> stringResource(R.string.text_1_minute)
                else -> stringResource(R.string.x_minutes, minutes)
            },
            if (completedSets > 0) stringResource(R.string.x_of_x_sets, completedSets, totalSets) else null,
            if (volumeKg > 0) volumeText(volumeKg, imperial) else null,
        )
    return if (parts.isEmpty()) "" else parts.joinToString(", ", postfix = ".")
}

/** A bodyweight movement has no bar, unless it had a weight last time. */
private val RecapExercise.hasVolume: Boolean
    get() = volumeKg > 0 || (previousVolumeKg ?: 0.0) > 0

private const val NOTICEABLE_KG = 0.05
private const val HALF_MINUTE = 30L
