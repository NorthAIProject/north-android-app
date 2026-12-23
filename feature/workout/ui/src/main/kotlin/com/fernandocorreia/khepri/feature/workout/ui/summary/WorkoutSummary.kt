package com.fernandocorreia.khepri.feature.workout.ui.summary

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.ShrinkingText
import com.fernandocorreia.khepri.core.ui.isLargeText
import com.fernandocorreia.khepri.core.ui.wholeNumber
import com.fernandocorreia.khepri.feature.workout.domain.model.LiftMath
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import com.fernandocorreia.khepri.feature.workout.domain.model.WorkoutPhase
import com.fernandocorreia.khepri.feature.workout.domain.model.WorkoutRecap
import com.fernandocorreia.khepri.feature.workout.ui.R as WorkoutR
import com.fernandocorreia.khepri.feature.workout.ui.session.TABULAR
import com.fernandocorreia.khepri.feature.workout.ui.session.WorkoutEvent
import com.fernandocorreia.khepri.feature.workout.ui.session.clock
import com.fernandocorreia.khepri.feature.workout.ui.session.text
import java.time.Instant

/** What was done, and whether the account has it. */
@Composable
internal fun WorkoutSummary(
    workout: Workout,
    recap: WorkoutRecap?,
    imperial: Boolean,
    onEvent: (WorkoutEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier.fillMaxSize().testTag("workout-summary"), color = KhepriTheme.colors.background) {
        Column(Modifier.safeDrawingPadding()) {
            Column(
                Modifier.weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = KhepriTheme.spacing.xl, vertical = KhepriTheme.spacing.lg),
                verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Heading()
                Stats(workout, imperial)
                if (recap != null && (workout.recorded != null || workout.logged.isNotEmpty())) {
                    RecapCard(recap.sentence ?: workout.sentence(imperial), recap, imperial)
                }
                Kept(workout)
            }
            Actions(workout.recorded != null, onEvent)
        }
    }
}

@Composable
private fun Heading() {
    Column(
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painterResource(WorkoutR.drawable.ic_check_circle),
            contentDescription = null,
            tint = KhepriTheme.colors.signal,
            modifier = Modifier.size(64.dp),
        )
        Text(
            stringResource(R.string.workout_done),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
    }
}

/** Two columns, so a long duration or a five-digit volume shrinks instead of breaking; one at large text. */
@Composable
private fun Stats(workout: Workout, imperial: Boolean) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
        headlineStats(workout, imperial).chunked(if (isLargeText()) 1 else 2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg)) {
                row.forEach { (value, label) -> Stat(value, label, Modifier.weight(1f)) }
                if (row.size == 1 && !isLargeText()) Column(Modifier.weight(1f)) {}
            }
        }
    }
}

@Composable
private fun headlineStats(workout: Workout, imperial: Boolean): List<Pair<String, String>> = buildList {
    add(workout.duration().clock() to stringResource(R.string.time_2))
    add(stringResource(R.string.x_x_9, workout.completedSets, workout.totalSets) to stringResource(R.string.sets_2))
    if (workout.volumeKg > 0) {
        val label = stringResource(if (imperial) R.string.lb_lifted else R.string.kg_lifted)
        add(wholeNumber(LiftMath.shown(workout.volumeKg, imperial)) to label)
    }
    workout.recorded?.caloriesBurned?.let { add(wholeNumber(it) to stringResource(R.string.kcal_2)) }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}) {
        ShrinkingText(value, MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = TABULAR))
        Eyebrow(label)
    }
}

/** What the account has of it, and what it does not. */
@Composable
private fun Kept(workout: Workout) {
    val lines =
        listOfNotNull(
            workout.unsavedSets
                .takeIf { it > 0 }
                ?.let { stringResource(R.string.x_of_your_sets_could_not_be_saved_to, it) },
            if (workout.recorded != null) stringResource(R.string.saved_to_your_activity_your_coach_will)
            else workout.notice?.text(),
        )
    lines.forEach {
        Text(
            it,
            style = MaterialTheme.typography.bodySmall,
            color = KhepriTheme.colors.mutedForeground,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Actions(isRecorded: Boolean, onEvent: (WorkoutEvent) -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = KhepriTheme.spacing.xl, vertical = KhepriTheme.spacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ProminentButton(
            stringResource(R.string.done),
            { onEvent(WorkoutEvent.Close) },
            Modifier.testTag("summary-done"),
        )
        if (isRecorded) {
            TextButton({ onEvent(WorkoutEvent.SeeProgress) }, Modifier.testTag("summary-progress")) {
                Text(stringResource(R.string.see_progress), color = KhepriTheme.colors.signal)
            }
        }
    }
}

internal fun Workout.duration() = movingTime((phase as? WorkoutPhase.Finished)?.at ?: Instant.EPOCH)
