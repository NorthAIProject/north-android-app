package com.fernandocorreia.khepri.feature.friends.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.friends.domain.model.CardExercise
import com.fernandocorreia.khepri.feature.friends.domain.model.WorkoutCard
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * iOS `WorkoutCardView`: what a workout came to, its two biggest exercises and its records. A button when [onClick] is
 * given; otherwise the row it is in reads it.
 */
@Composable
internal fun WorkoutCardView(card: WorkoutCard, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val touch = onClick?.let { Modifier.clickable(role = Role.Button, onClick = it) } ?: Modifier
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KhepriTheme.radii.control))
            .background(KhepriTheme.colors.muted)
            .then(touch)
            .padding(KhepriTheme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
    ) {
        CardStats(card)
        card.top.forEach { ExerciseLine(it) }
        RecordChips(card.recordNames, card.unnamedRecords)
    }
}

@Composable
internal fun CardStats(card: WorkoutCard) {
    val stats = statsText(card)
    if (stats.isNotEmpty()) {
        Text(stats, style = MaterialTheme.typography.bodySmall, color = KhepriTheme.colors.mutedForeground)
    }
}

/** The name, and its best set at the end or under it when both do not fit. */
@Composable
private fun ExerciseLine(exercise: CardExercise) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(exercise.name, Modifier.padding(end = KhepriTheme.spacing.sm), style = MaterialTheme.typography.bodyMedium)
        exercise.best?.let {
            Text(
                bestText(it),
                style = MaterialTheme.typography.bodySmall,
                color = KhepriTheme.colors.mutedForeground,
            )
        }
    }
}

@Composable
private fun RecordChips(names: List<String>, unnamed: Int) {
    if (names.isEmpty() && unnamed == 0) return
    val record = stringResource(R.string.pr)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        names.forEach { SignalChip(record + SEPARATOR + it) }
        if (unnamed > 0) SignalChip("+$unnamed $record")
    }
}

@Composable
internal fun SignalChip(text: String, modifier: Modifier = Modifier) {
    val signal = KhepriTheme.colors.signal
    Text(
        text,
        modifier.background(signal.copy(alpha = 0.15f), CircleShape).padding(horizontal = 8.dp, vertical = 3.dp),
        style = MaterialTheme.typography.labelMedium,
        color = KhepriTheme.colors.signalText,
    )
}

/** A card under its name and day, as a profile lists it: one button that opens the workout. */
@Composable
internal fun WorkoutRow(card: WorkoutCard, zone: ZoneId, onClick: () -> Unit, modifier: Modifier = Modifier) {
    GroupedRow(modifier.testTag("workout-${card.id}"), onClick) {
        Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
            Text(titleLine(card, zone), style = MaterialTheme.typography.bodyMedium)
            WorkoutCardView(card)
        }
    }
}

@Preview
@Composable
private fun WorkoutRowPreview() {
    KhepriTheme { WorkoutRow(previewPushDay, ZoneOffset.UTC, onClick = {}) }
}
