package com.fernandocorreia.khepri.feature.workout.ui.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextAlign
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout

/** What End and Back ask. Its three answers are a column: they never fit side by side. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun EndDialog(
    workout: Workout,
    onDismiss: () -> Unit,
    onEvent: (WorkoutEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Column(Modifier.fillMaxWidth(), Arrangement.Top, Alignment.End) {
                Answer(stringResource(R.string.finish_and_save), "end-finish") { onEvent(WorkoutEvent.Finish) }
                Answer(stringResource(R.string.discard_workout), "end-discard", destructive = true) {
                    onEvent(WorkoutEvent.Discard)
                }
                Answer(stringResource(R.string.keep_going), "end-keep-going", onClick = onDismiss)
            }
        },
        // A dialog is its own window: the activity's resource-id switch does not reach it.
        modifier = modifier.semantics { testTagsAsResourceId = true },
        title = { Text(stringResource(R.string.end_this_workout)) },
        text = { Text(stringResource(R.string.x_of_x_sets_done, workout.completedSets, workout.totalSets)) },
        containerColor = KhepriTheme.colors.surface,
        titleContentColor = KhepriTheme.colors.foreground,
        textContentColor = KhepriTheme.colors.mutedForeground,
    )
}

@Composable
private fun Answer(text: String, tag: String, destructive: Boolean = false, onClick: () -> Unit) {
    TextButton(onClick, Modifier.testTag(tag)) {
        Text(
            text,
            color = if (destructive) KhepriTheme.colors.destructive else KhepriTheme.colors.signal,
            textAlign = TextAlign.End,
        )
    }
}
