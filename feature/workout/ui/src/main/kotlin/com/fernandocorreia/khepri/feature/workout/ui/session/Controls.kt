package com.fernandocorreia.khepri.feature.workout.ui.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.isLargeText
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import java.time.Duration

/** The one thing to press next: the set in hand done, or the rest running down. */
@Composable
internal fun Controls(
    workout: Workout,
    times: () -> WorkoutTimes,
    onEvent: (WorkoutEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (workout.restEndsAt != null) {
        Rest(workout.isPaused, times, onEvent, modifier)
    } else {
        ProminentButton(
            if (workout.isLastSet) stringResource(R.string.finish_workout)
            else stringResource(R.string.done_set_x, workout.setNumber),
            // The weight comes before the next step: the set only counts once it has been entered.
            onClick = { onEvent(WorkoutEvent.EnterSet) },
            modifier = modifier.testTag("set-done"),
            enabled = !workout.isPaused,
        )
    }
}

@Composable
private fun Rest(
    isPaused: Boolean,
    times: () -> WorkoutTimes,
    onEvent: (WorkoutEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Eyebrow(stringResource(R.string.rest), color = KhepriTheme.colors.signal)
        Countdown(isPaused, times)
        if (isLargeText()) {
            LongerRest(!isPaused, { onEvent(WorkoutEvent.LongerRest) }, Modifier.fillMaxWidth())
            SkipRest(!isPaused, { onEvent(WorkoutEvent.SkipRest) })
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LongerRest(!isPaused, { onEvent(WorkoutEvent.LongerRest) })
                SkipRest(!isPaused, { onEvent(WorkoutEvent.SkipRest) }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Countdown(isPaused: Boolean, times: () -> WorkoutTimes) {
    Text(
        if (isPaused) stringResource(R.string.paused) else (times().rest ?: Duration.ZERO).clock(),
        style = MaterialTheme.typography.displayMedium.copy(fontFeatureSettings = TABULAR),
        fontWeight = FontWeight.Light,
        color = KhepriTheme.colors.foreground,
        textAlign = TextAlign.Center,
        modifier = Modifier.testTag("rest-countdown"),
    )
}

@Composable
private fun LongerRest(enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick,
        modifier.heightIn(min = 50.dp).testTag("rest-longer"),
        enabled = enabled,
        shape = RoundedCornerShape(KhepriTheme.radii.control),
    ) {
        Text(
            stringResource(R.string.text_15s),
            color = if (enabled) KhepriTheme.colors.foreground else KhepriTheme.colors.mutedForeground,
        )
    }
}

@Composable
private fun SkipRest(enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ProminentButton(stringResource(R.string.skip_rest), onClick, modifier.testTag("rest-skip"), enabled = enabled)
}
