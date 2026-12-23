package com.fernandocorreia.khepri.feature.training.ui.exercise

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.ExerciseArtwork
import com.fernandocorreia.khepri.core.model.ExerciseDetail
import com.fernandocorreia.khepri.core.ui.ErrorState
import com.fernandocorreia.khepri.core.ui.ExerciseArt
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.catalogWords
import com.fernandocorreia.khepri.core.ui.muscleSummary
import com.fernandocorreia.khepri.core.ui.openOrIgnore

/** The full exercise over whatever is open: the movement playing, how to do it, what it works, a video. */
@Composable
fun ExerciseScreen(viewModel: ExerciseViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ExerciseContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun ExerciseContent(state: ExerciseUiState, onEvent: (ExerciseEvent) -> Unit, modifier: Modifier = Modifier) {
    val exercise = state.exercise
    val name = (exercise as? Loadable.Content)?.value?.name
    Column(modifier.fillMaxSize().testTag("exercise-sheet")) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                name.orEmpty(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f).semantics { if (name != null) heading() },
            )
            TextButton(onClick = { onEvent(ExerciseEvent.Done) }, modifier = Modifier.testTag("exercise-done")) {
                Text(stringResource(R.string.done), fontWeight = FontWeight.SemiBold)
            }
        }
        when (exercise) {
            Loadable.Loading ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.testTag("exercise-loading"), color = KhepriTheme.colors.signal)
                }
            is Loadable.Failed ->
                ErrorState(
                    exercise.error,
                    onRetry = { onEvent(ExerciseEvent.Reload) },
                    title = stringResource(R.string.exercise_unavailable),
                )
            is Loadable.Content -> ExerciseBody(exercise.value, state.playing, { onEvent(ExerciseEvent.TogglePlaying) })
        }
    }
}

@Composable
private fun ExerciseBody(
    exercise: ExerciseDetail,
    playing: Boolean,
    onTogglePlaying: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val browser = LocalUriHandler.current
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        exercise.art?.let { Movement(exercise.name, it, playing, onTogglePlaying) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Tag(catalogWords(exercise.difficulty))
            Tag(
                if (exercise.equipment == "none") stringResource(R.string.no_equipment_2)
                else catalogWords(exercise.equipment)
            )
            Tag(catalogWords(exercise.category))
        }
        Section(stringResource(R.string.works), muscleSummary(exercise))
        if (exercise.instructions.isNotEmpty()) Section(stringResource(R.string.how_to), exercise.instructions)
        exercise.videoUrl?.let { video ->
            OutlinedButton(onClick = { browser.openOrIgnore(video) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.watch_on_youtube))
            }
        }
    }
}

@Composable
private fun Movement(name: String, art: ExerciseArtwork, playing: Boolean, onToggle: () -> Unit) {
    val description = stringResource(R.string.x_demonstration, name)
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ExerciseArt(
            art,
            Modifier.widthIn(max = 320.dp)
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .clickable(
                    onClickLabel = stringResource(if (playing) R.string.art_pause else R.string.art_play),
                    onClick = onToggle,
                )
                .semantics { contentDescription = description }
                .testTag("exercise-art"),
            playing = playing,
        )
        Text(
            art.credit,
            style = MaterialTheme.typography.labelSmall,
            color = KhepriTheme.colors.mutedForeground,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Section(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Eyebrow(title, Modifier.semantics { heading() })
        Text(body, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun Tag(text: String) {
    if (text.isBlank()) return
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        modifier =
            Modifier.clip(CircleShape).background(KhepriTheme.colors.muted).padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

@Preview
@Composable
private fun ExerciseContentPreview() {
    KhepriTheme {
        ExerciseContent(
            ExerciseUiState(
                Loadable.Content(
                    ExerciseDetail(
                        slug = "push-up",
                        name = "Push-Up",
                        primaryMuscles = listOf("chest"),
                        secondaryMuscles = listOf("triceps", "shoulders"),
                        category = "strength",
                        difficulty = "beginner",
                        instructions = "Lie face down with your hands shoulder-width apart.",
                        videoUrl = "https://youtu.be/example",
                    )
                )
            ),
            onEvent = {},
        )
    }
}

@Preview
@Composable
private fun ExerciseFailedPreview() {
    KhepriTheme {
        ExerciseContent(ExerciseUiState(Loadable.Failed(AppError.Network(interrupted = false))), onEvent = {})
    }
}

@Preview
@Composable
private fun ExerciseLoadingPreview() {
    KhepriTheme { ExerciseContent(ExerciseUiState(), onEvent = {}) }
}
