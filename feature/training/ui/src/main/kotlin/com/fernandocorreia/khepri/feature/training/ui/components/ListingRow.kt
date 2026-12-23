package com.fernandocorreia.khepri.feature.training.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.ExerciseArtwork
import com.fernandocorreia.khepri.core.ui.ExerciseArt
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.catalogWords
import com.fernandocorreia.khepri.feature.training.domain.model.ExerciseListing

/** An exercise of the library: its drawing, its name, what it works and what it takes. */
@Composable
internal fun ListingRow(
    exercise: ExerciseListing,
    art: ExerciseArtwork?,
    onWantArt: (String) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val wantArt by rememberUpdatedState(onWantArt)
    if (exercise.hasArt) LaunchedEffect(exercise.slug) { wantArt(exercise.slug) }
    val equipment =
        if (exercise.equipment == "none") stringResource(R.string.no_equipment)
        else exercise.equipment.replace('_', ' ')
    val muscles = exercise.primaryMuscles.joinToString(", ", transform = ::catalogWords)
    GroupedRow(modifier, onClick = onClick) {
        ExerciseArt(art, Modifier.size(44.dp), playing = false)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(exercise.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                listOf(muscles, equipment).filter { it.isNotEmpty() }.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = KhepriTheme.colors.mutedForeground,
            )
        }
    }
}
