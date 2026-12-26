package com.fernandocorreia.khepri.feature.progress.ui.check.form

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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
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

/** One pose: its last photo to compare with, and the new one, which a tap takes, chooses or removes. */
@Composable
internal fun PoseRow(
    pose: Pose,
    state: NewCheckUiState,
    onEvent: (NewCheckEvent) -> Unit,
    hasCamera: Boolean,
    modifier: Modifier = Modifier,
) {
    val spacing = KhepriTheme.spacing
    ControlRow(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(pose.label), style = MaterialTheme.typography.titleMedium)
                    if (pose == Pose.Back) QuietText(stringResource(R.string.optional))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
                    LastPhoto(pose, state)
                    NewPhoto(pose, state, onEvent, hasCamera)
                }
            }
            state.chosen.problems[pose]?.let { problem ->
                IconLine(
                    stringResource(
                        when (problem) {
                            PhotoProblem.Unreadable -> R.string.that_photo_couldnt_be_read
                            PhotoProblem.NoCamera -> R.string.plan_import_no_camera
                        }
                    ),
                    R.drawable.ic_error,
                    KhepriTheme.colors.destructive,
                    Modifier.testTag("pose-problem").semantics { liveRegion = LiveRegionMode.Polite },
                )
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
    Framed(caption, Modifier.clearAndSetSemantics { contentDescription = spoken }) { frame ->
        if (missing == null) PhotoFrame(last?.let { state.lastFrames[it.mediaId] }, caption, frame)
        else Placeholder(missing, frame)
    }
}

@Composable
private fun NewPhoto(pose: Pose, state: NewCheckUiState, onEvent: (NewCheckEvent) -> Unit, hasCamera: Boolean) {
    val photo = state.chosen.frames[pose]
    val isPreparing = pose in state.chosen.preparing
    val caption = stringResource(R.string.now)
    val invites = stringResource(if (isPreparing) R.string.preparing else R.string.take_or_choose)
    val stands = if (photo == null || isPreparing) invites else stringResource(R.string.photo_chosen)
    val spoken = "${stringResource(pose.label)}, $caption"
    Box {
        Framed(
            caption,
            Modifier.clip(RoundedCornerShape(KhepriTheme.radii.small))
                .clickable(enabled = !isPreparing && state.work == null, role = Role.Button) {
                    onEvent(NewCheckEvent.Show(FormOverlay.Source(pose)))
                }
                .semantics {
                    contentDescription = spoken
                    stateDescription = stands
                }
                .testTag("pose-${pose.name.lowercase()}"),
        ) { frame ->
            if (photo == null) Placeholder(invites, frame, isInvitation = true)
            else PhotoFrame(photo, caption, frame.busy(isPreparing).clearAndSetSemantics {})
        }
        SourceMenu(pose, photo, state.overlay == FormOverlay.Source(pose), onEvent, hasCamera)
    }
}

@Composable
private fun SourceMenu(
    pose: Pose,
    photo: ImageBitmap?,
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
            RowAction(stringResource(R.string.remove_photo), R.drawable.ic_delete, "pose-remove", destructive = true) {
                    onEvent(NewCheckEvent.RemovePhoto(pose))
                }
                .takeIf { photo != null },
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

/** What stands where there is no photo; an [isInvitation] has the camera over it. */
@Composable
private fun Placeholder(text: String, modifier: Modifier = Modifier, isInvitation: Boolean = false) {
    val shape = RoundedCornerShape(KhepriTheme.radii.small)
    val color = if (isInvitation) KhepriTheme.colors.signal else KhepriTheme.colors.mutedForeground
    Column(
        modifier
            .border(1.dp, if (isInvitation) color else KhepriTheme.colors.border, shape)
            .padding(KhepriTheme.spacing.xs)
            .clearAndSetSemantics {},
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (isInvitation) {
            Icon(painterResource(ProgressR.drawable.ic_camera), contentDescription = null, tint = color)
        }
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
