package com.fernandocorreia.khepri.feature.training.ui.day

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.ExerciseArtwork
import com.fernandocorreia.khepri.core.ui.ExerciseArt
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.training.domain.model.PlanExercise
import com.fernandocorreia.khepri.feature.training.ui.R as TrainingR
import com.fernandocorreia.khepri.feature.training.ui.components.prescription
import kotlinx.coroutines.launch

/**
 * One exercise of a day: a tap opens it. With [edits], a swipe towards the start removes it and one towards the end
 * swaps it, and touch and hold or the button at its end opens everything that can be done to it.
 */
@Composable
internal fun ExerciseRow(
    exercise: PlanExercise,
    art: ExerciseArtwork?,
    edits: RowEdits?,
    onEvent: (DayEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val slug = exercise.catalogSlug
    val latest by rememberUpdatedState(onEvent)
    if (slug != null && exercise.hasArt) LaunchedEffect(slug) { latest(DayEvent.WantArt(slug)) }
    val open = slug?.let { { onEvent(DayEvent.Open(it)) } }
    if (edits == null) {
        Exercise(exercise, art, open, onHold = null, modifier)
    } else {
        Editable(exercise, art, edits, open, onEvent, modifier)
    }
}

@Composable
private fun Editable(
    exercise: PlanExercise,
    art: ExerciseArtwork?,
    edits: RowEdits,
    onOpen: (() -> Unit)?,
    onEvent: (DayEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    var menu by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // Not saved: a row that comes back would come back swiped away.
    val swipe = remember { SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled) { width -> width / 2 } }
    SwipeToDismissBox(
        state = swipe,
        backgroundContent = { SwipeBackground(swipe.dismissDirection) },
        modifier = modifier,
        gesturesEnabled = edits.enabled,
        onDismiss = { towards ->
            // It settles again: a removal can fail, and the row that takes its place is drawn in this one.
            scope.launch { swipe.reset() }
            when (towards) {
                SwipeToDismissBoxValue.EndToStart -> onEvent(DayEvent.Remove(edits.index))
                SwipeToDismissBoxValue.StartToEnd -> onEvent(DayEvent.Swap(edits.index))
                SwipeToDismissBoxValue.Settled -> Unit
            }
        },
    ) {
        Exercise(exercise, art, onOpen ?: { menu = true }, onHold = { menu = true }) {
            Box {
                IconButton(onClick = { menu = true }, modifier = Modifier.testTag("exercise-options-${edits.index}")) {
                    Icon(
                        painterResource(TrainingR.drawable.ic_more),
                        stringResource(R.string.exercise_options, exercise.name),
                        tint = KhepriTheme.colors.mutedForeground,
                    )
                }
                EditMenu(menu, edits, onDismiss = { menu = false }, onEvent)
            }
        }
    }
}

@Composable
private fun Exercise(
    exercise: PlanExercise,
    art: ExerciseArtwork?,
    onOpen: (() -> Unit)?,
    onHold: (() -> Unit)?,
    modifier: Modifier = Modifier,
    end: @Composable () -> Unit = {},
) {
    val touch =
        if (onOpen == null) Modifier.semantics(mergeDescendants = true) {}
        else Modifier.combinedClickable(role = Role.Button, onLongClick = onHold, onClick = onOpen)
    Row(
        modifier.fillMaxWidth().background(KhepriTheme.colors.surface),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).then(touch).padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExerciseArt(art, Modifier.size(48.dp), playing = false)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(exercise.name, style = MaterialTheme.typography.bodyLarge)
                Text(
                    prescription(exercise),
                    style = MaterialTheme.typography.bodyMedium,
                    color = KhepriTheme.colors.mutedForeground,
                )
                exercise.formCues
                    ?.takeIf { it.isNotEmpty() }
                    ?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = KhepriTheme.colors.mutedForeground,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
            }
        }
        end()
    }
}

@Composable
private fun EditMenu(open: Boolean, edits: RowEdits, onDismiss: () -> Unit, onEvent: (DayEvent) -> Unit) {
    val pick = { event: DayEvent ->
        onDismiss()
        onEvent(event)
    }
    val index = edits.index
    DropdownMenu(
        expanded = open,
        onDismissRequest = onDismiss,
        // Its own window: Maestro finds the items by id only with this.
        modifier = Modifier.semantics { testTagsAsResourceId = true },
    ) {
        Item(R.string.change_sets_reps, TrainingR.drawable.ic_tune, "exercise-prescribe", edits.enabled) {
            pick(DayEvent.Prescribe(index))
        }
        Item(R.string.swap_exercise, TrainingR.drawable.ic_swap, "exercise-swap", edits.enabled) {
            pick(DayEvent.Swap(index))
        }
        if (index > 0) {
            Item(R.string.move_up, TrainingR.drawable.ic_arrow_up, "exercise-up", edits.enabled) {
                pick(DayEvent.Move(index, up = true))
            }
        }
        if (!edits.isLast) {
            Item(R.string.move_down, TrainingR.drawable.ic_arrow_down, "exercise-down", edits.enabled) {
                pick(DayEvent.Move(index, up = false))
            }
        }
        val remove = KhepriTheme.colors.destructive
        Item(R.string.remove, TrainingR.drawable.ic_delete, "exercise-remove", edits.enabled, remove) {
            pick(DayEvent.Remove(index))
        }
    }
}

@Composable
private fun Item(
    @StringRes label: Int,
    @DrawableRes icon: Int,
    tag: String,
    enabled: Boolean,
    color: Color = KhepriTheme.colors.foreground,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(stringResource(label), color = color, style = MaterialTheme.typography.bodyLarge) },
        onClick = onClick,
        leadingIcon = { Icon(painterResource(icon), contentDescription = null, tint = color) },
        enabled = enabled,
        modifier = Modifier.testTag(tag),
    )
}

@Composable
private fun SwipeBackground(towards: SwipeToDismissBoxValue) {
    val isSwap = towards == SwipeToDismissBoxValue.StartToEnd
    val color = if (isSwap) KhepriTheme.colors.signal else KhepriTheme.colors.destructive
    Row(
        Modifier.fillMaxSize().background(color).padding(horizontal = 24.dp),
        horizontalArrangement = if (isSwap) Arrangement.Start else Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(if (isSwap) R.string.swap else R.string.remove),
            style = MaterialTheme.typography.labelLarge,
            color = if (isSwap) KhepriTheme.colors.primaryForeground else MaterialTheme.colorScheme.onError,
        )
    }
}
