package com.fernandocorreia.khepri.feature.progress.ui.check.form

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.progress.domain.model.FaceBox
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.ui.R as ProgressR
import com.fernandocorreia.khepri.feature.progress.ui.check.label
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText

/**
 * A photo as it will be sent, whole and in its own shape, and the box that hides a face in it: held and dragged, or
 * moved with the buttons. Until the face was looked for nothing of the photo shows.
 */
@Composable
internal fun MaskedPreview(
    pose: Pose,
    frame: MaskedFrame,
    isHiding: Boolean,
    enabled: Boolean,
    onEvent: (NewCheckEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = stringResource(R.string.progress_photo_preview, stringResource(pose.label))
    Column(modifier, verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
        val image = frame.image
        val shape = image?.let { it.width.toFloat() / it.height } ?: PORTRAIT
        Box(
            Modifier.widthIn(max = WIDEST)
                .fillMaxWidth()
                .aspectRatio(shape)
                .clip(RoundedCornerShape(KhepriTheme.radii.small))
                .background(KhepriTheme.colors.muted)
                .testTag("preview-${pose.name.lowercase()}")
        ) {
            if (image == null) {
                if (!frame.isUnreadable) CircularProgressIndicator(Modifier.align(Alignment.Center))
            } else {
                Image(image, name, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
                frame.place?.box?.takeIf { isHiding }?.let { FaceOutline(pose, it, enabled, onEvent) }
            }
        }
        if (isHiding) {
            QuietText(
                stringResource(
                    when (frame.place?.isFound) {
                        null -> R.string.progress_face_looking
                        true -> R.string.progress_face_found
                        false -> R.string.progress_face_none
                    }
                ),
                Modifier.testTag("face-note-${pose.name.lowercase()}").semantics {
                    liveRegion = LiveRegionMode.Polite
                },
            )
            if (frame.place != null) {
                QuietText(stringResource(R.string.progress_face_hold))
                FaceButtons(pose, enabled, onEvent)
            }
        }
    }
}

/**
 * Two lines, so it shows on a light photo and on a dark one, and a thicker one while it is held. It moves only then: a
 * swipe that starts on it scrolls the page, and never uncovers the face.
 */
@Composable
private fun FaceOutline(pose: Pose, box: FaceBox, enabled: Boolean, onEvent: (NewCheckEvent) -> Unit) {
    val send by rememberUpdatedState(onEvent)
    val name = stringResource(R.string.progress_face_box)
    val haptics = LocalHapticFeedback.current
    var isHeld by remember { mutableStateOf(false) }
    val colors = KhepriTheme.colors
    val shownHeld = isHeld && enabled
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = constraints.maxWidth.toDouble()
        val tall = constraints.maxHeight.toDouble()
        Box(
            Modifier.offset(maxWidth * box.x.toFloat(), maxHeight * box.y.toFloat())
                .size(maxWidth * box.width.toFloat(), maxHeight * box.height.toFloat())
                .border(if (shownHeld) HELD else 1.5.dp, if (shownHeld) colors.primary else colors.foreground)
                .border(3.dp, if (shownHeld) colors.primary else colors.background)
                .semantics { contentDescription = name }
                .testTag("face-box-${pose.name.lowercase()}")
                .pointerInput(pose, enabled, wide, tall) {
                    isHeld = false
                    if (!enabled) return@pointerInput
                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            isHeld = true
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onDragEnd = { isHeld = false },
                        onDragCancel = { isHeld = false },
                    ) { change, drag ->
                        change.consume()
                        send(NewCheckEvent.MoveBox(pose, drag.x / wide, drag.y / tall))
                    }
                }
        )
    }
}

/** What a finger does to the box, for everyone who does not drag. */
@Composable
private fun FaceButtons(pose: Pose, enabled: Boolean, onEvent: (NewCheckEvent) -> Unit) {
    val moves =
        listOf(
            BoxMove(R.string.progress_face_left, ProgressR.drawable.ic_chevron_left, "left", move(pose, -STEP, 0.0)),
            BoxMove(R.string.progress_face_right, ProgressR.drawable.ic_chevron_right, "right", move(pose, STEP, 0.0)),
            BoxMove(R.string.progress_face_up, R.drawable.ic_arrow_up, "up", move(pose, 0.0, -STEP)),
            BoxMove(R.string.progress_face_down, R.drawable.ic_arrow_down, "down", move(pose, 0.0, STEP)),
            BoxMove(
                R.string.progress_face_smaller,
                R.drawable.ic_remove,
                "smaller",
                NewCheckEvent.SizeBox(pose, 1 / GROWTH),
            ),
            BoxMove(R.string.progress_face_bigger, R.drawable.ic_add, "bigger", NewCheckEvent.SizeBox(pose, GROWTH)),
        )
    FlowRow {
        moves.forEach { move ->
            IconButton(
                onClick = { onEvent(move.event) },
                enabled = enabled,
                modifier = Modifier.testTag("face-${move.tag}-${pose.name.lowercase()}"),
            ) {
                Icon(painterResource(move.icon), contentDescription = stringResource(move.name))
            }
        }
    }
}

private class BoxMove(val name: Int, val icon: Int, val tag: String, val event: NewCheckEvent)

private fun move(pose: Pose, dx: Double, dy: Double) = NewCheckEvent.MoveBox(pose, dx, dy)

private const val STEP = 0.02
private const val GROWTH = 1.15
private const val PORTRAIT = 0.75f
private val WIDEST = 320.dp
private val HELD = 5.dp
