package com.fernandocorreia.khepri.feature.progress.ui.check.form

import androidx.annotation.DrawableRes
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ActionMenu
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.IconLine
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.RowAction
import com.fernandocorreia.khepri.core.ui.ShrinkingText
import com.fernandocorreia.khepri.core.ui.busy
import com.fernandocorreia.khepri.core.ui.hasCamera
import com.fernandocorreia.khepri.core.ui.isLargeText
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.ui.R as ProgressR
import com.fernandocorreia.khepri.feature.progress.ui.check.PhotoFrame
import com.fernandocorreia.khepri.feature.progress.ui.check.label
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText

/** One pose: its last photo to compare with, and the new one just as it will be sent. */
@Composable
internal fun PoseRow(
    pose: Pose,
    state: NewCheckUiState,
    onEvent: (NewCheckEvent) -> Unit,
    hasCamera: Boolean,
    modifier: Modifier = Modifier,
) {
    val spacing = KhepriTheme.spacing
    val isChosen = pose in state.chosen.files
    ControlRow(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(pose.label), style = MaterialTheme.typography.titleMedium)
                    QuietText(stringResource(pose.use(state.reading != null)))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
                    LastPhoto(pose, state)
                    if (!isChosen) NewPhoto(pose, state, onEvent, hasCamera)
                }
            }
            if (isChosen) ChosenPhoto(pose, state, onEvent, hasCamera)
            PoseProblem(pose, state)
        }
    }
}

/** What a photo of this pose is good for. */
private fun Pose.use(isRead: Boolean): Int =
    when {
        isRead && this == Pose.Front -> R.string.progress_photo_best
        isRead -> R.string.progress_photo_helps
        this == Pose.Back -> R.string.optional
        else -> R.string.progress_photo_comparing
    }

@Composable
private fun PoseProblem(pose: Pose, state: NewCheckUiState) {
    val problem =
        state.chosen.problems[pose] ?: PhotoProblem.Unreadable.takeIf { state.masks[pose]?.isUnreadable == true }
    val text =
        when (problem) {
            PhotoProblem.Unreadable -> R.string.that_photo_couldnt_be_read
            PhotoProblem.NoCamera -> R.string.plan_import_no_camera
            null -> return
        }
    IconLine(
        stringResource(text),
        R.drawable.ic_error,
        KhepriTheme.colors.destructive,
        Modifier.testTag("pose-problem").semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun ChosenPhoto(pose: Pose, state: NewCheckUiState, onEvent: (NewCheckEvent) -> Unit, hasCamera: Boolean) {
    val isPreparing = pose in state.chosen.preparing
    val enabled = state.work == null && !isPreparing
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
        MaskedPreview(
            pose,
            state.masks[pose] ?: MaskedFrame(),
            state.choices.hideFace,
            enabled,
            onEvent,
            Modifier.busy(isPreparing),
        )
        FlowRow {
            Box {
                TextButton(
                    onClick = { onEvent(NewCheckEvent.Show(FormOverlay.Source(pose))) },
                    enabled = enabled,
                    modifier = Modifier.testTag("pose-${pose.name.lowercase()}-change"),
                ) {
                    Text(stringResource(R.string.progress_photo_change))
                }
                SourceMenu(pose, state.overlay == FormOverlay.Source(pose), onEvent, hasCamera)
            }
            TextButton(
                onClick = { onEvent(NewCheckEvent.RemovePhoto(pose)) },
                enabled = enabled,
                modifier = Modifier.testTag("pose-${pose.name.lowercase()}-remove"),
            ) {
                Text(stringResource(R.string.progress_photo_remove))
            }
        }
    }
}

@Composable
private fun LastPhoto(pose: Pose, state: NewCheckUiState) {
    val last = state.last?.get(pose)
    val caption = stringResource(R.string.last)
    // Said only once it is known.
    val missing = if (state.last != null && last == null) stringResource(R.string.no_earlier_photo) else null
    val spoken = listOfNotNull(stringResource(pose.label), missing ?: caption).joinToString(", ")
    val isLocked = last != null && !state.gate.isOpen
    val locked = stringResource(R.string.progress_locked)
    Framed(
        caption,
        Modifier.clearAndSetSemantics { contentDescription = if (isLocked) "$spoken, $locked" else spoken },
    ) { frame ->
        when {
            missing != null -> Placeholder(missing, frame)
            isLocked -> Placeholder("", frame, ProgressR.drawable.ic_lock)
            else -> PhotoFrame(last?.let { state.lastFrames[it.mediaId] }, caption, frame)
        }
    }
}

@Composable
private fun NewPhoto(pose: Pose, state: NewCheckUiState, onEvent: (NewCheckEvent) -> Unit, hasCamera: Boolean) {
    val isPreparing = pose in state.chosen.preparing
    val enabled = !isPreparing && state.work == null
    val caption = stringResource(R.string.now)
    val invites = stringResource(if (isPreparing) R.string.preparing else R.string.take_or_choose)
    val spoken = "${stringResource(pose.label)}, $caption"
    Box {
        Framed(
            caption,
            Modifier.clip(RoundedCornerShape(KhepriTheme.radii.small))
                .clickable(enabled = enabled, role = Role.Button) {
                    onEvent(NewCheckEvent.Show(FormOverlay.Source(pose)))
                }
                .semantics {
                    contentDescription = spoken
                    stateDescription = invites
                }
                .testTag("pose-${pose.name.lowercase()}"),
        ) { frame ->
            val color = if (enabled) KhepriTheme.colors.signal else KhepriTheme.colors.mutedForeground
            Placeholder(invites, frame, ProgressR.drawable.ic_camera, color)
        }
        SourceMenu(pose, state.overlay == FormOverlay.Source(pose), onEvent, hasCamera)
    }
}

@Composable
private fun SourceMenu(
    pose: Pose,
    open: Boolean,
    onEvent: (NewCheckEvent) -> Unit,
    hasCamera: Boolean,
) {
    ActionMenu(
        open,
        listOfNotNull(
            RowAction(stringResource(R.string.photo_library), ProgressR.drawable.ic_photo, "pose-library") {
                onEvent(NewCheckEvent.PickPhoto(pose))
            },
            RowAction(stringResource(R.string.take_photo), ProgressR.drawable.ic_camera, "pose-camera") {
                    onEvent(NewCheckEvent.TakePhoto(pose))
                }
                .takeIf { hasCamera },
        ),
        onDismiss = { onEvent(NewCheckEvent.Show(null)) },
    )
}

/** A frame with its [caption] under it. */
@Composable
private fun Framed(caption: String, modifier: Modifier = Modifier, content: @Composable (Modifier) -> Unit) {
    Column(
        modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        content(Modifier.size(if (isLargeText()) LARGE_FRAME else FRAME))
        QuietText(caption)
    }
}

/** What stands where no photo shows: [text], with an [icon] over it. */
@Composable
private fun Placeholder(
    text: String,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    color: Color = KhepriTheme.colors.mutedForeground,
) {
    val shape = RoundedCornerShape(KhepriTheme.radii.small)
    Column(
        modifier.border(1.dp, color, shape).padding(KhepriTheme.spacing.xs).clearAndSetSemantics {},
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (icon != null) Icon(painterResource(icon), contentDescription = null, tint = color)
        if (text.isEmpty()) return@Column
        ShrinkingText(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = null,
            textAlign = TextAlign.Center,
            maxLines = 3,
        )
    }
}

private val FRAME = DpSize(75.dp, 100.dp)
private val LARGE_FRAME = DpSize(120.dp, 160.dp)
