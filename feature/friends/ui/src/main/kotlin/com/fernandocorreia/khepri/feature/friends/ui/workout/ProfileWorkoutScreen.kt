package com.fernandocorreia.khepri.feature.friends.ui.workout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionPage
import com.fernandocorreia.khepri.core.ui.abbreviatedDate
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.feature.friends.domain.model.CardExercise
import com.fernandocorreia.khepri.feature.friends.ui.components.CardStats
import com.fernandocorreia.khepri.feature.friends.ui.components.RecordChip
import com.fernandocorreia.khepri.feature.friends.ui.components.SEPARATOR
import com.fernandocorreia.khepri.feature.friends.ui.components.detailText

/** One finished workout: who did it and when, then every exercise. */
@Composable
fun ProfileWorkoutScreen(viewModel: ProfileWorkoutViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ProfileWorkoutContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun ProfileWorkoutContent(
    state: ProfileWorkoutUiState,
    onEvent: (ProfileWorkoutEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    SectionPage(
        state.title,
        state.page,
        onBack = { onEvent(ProfileWorkoutEvent.Back) },
        onRefresh = { onEvent(ProfileWorkoutEvent.Refresh) },
        tag = "profile-workout",
        modifier = modifier,
        failedTitle = stringResource(R.string.workouts_did_not_load),
    ) { card ->
        GroupedSection {
            GroupedRow {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
                    Text(card.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
                    Text(
                        state.author +
                            SEPARATOR +
                            abbreviatedDate(card.endedAt.atZone(state.zone).toLocalDate(), appLocale()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = KhepriTheme.colors.mutedForeground,
                    )
                    CardStats(card)
                }
            }
        }
        if (card.exercises.isNotEmpty()) {
            GroupedSection(Modifier.testTag("workout-exercises")) { card.exercises.forEach { ExerciseRow(it) } }
        }
    }
}

@Composable
private fun ExerciseRow(exercise: CardExercise) {
    GroupedRow {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(exercise.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            val detail = detailText(exercise)
            if (detail.isNotEmpty()) {
                Text(detail, style = MaterialTheme.typography.bodySmall, color = KhepriTheme.colors.mutedForeground)
            }
        }
        if (exercise.isRecord) RecordChip(stringResource(R.string.pr))
    }
}

@Preview
@Composable
private fun ProfileWorkoutPreview() {
    KhepriTheme { ProfileWorkoutContent(previewWorkout, onEvent = {}) }
}
