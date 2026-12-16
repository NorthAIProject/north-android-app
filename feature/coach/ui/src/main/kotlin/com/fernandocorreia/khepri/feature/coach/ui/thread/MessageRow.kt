package com.fernandocorreia.khepri.feature.coach.ui.thread

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.LocalReduceMotion
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.inlineMarkdown
import com.fernandocorreia.khepri.feature.coach.domain.model.Attachment
import com.fernandocorreia.khepri.feature.coach.domain.model.Role
import com.fernandocorreia.khepri.feature.coach.ui.R as CoachR

private const val BUBBLE_ALPHA = 0.18f
private const val DOTS = 3
private const val DOT_MS = 600
private const val DOT_STAGGER_MS = 200
private const val DOT_DIM = 0.3f

/**
 * A person's message as a tinted bubble on the right, under the files it carried (a message may be only a file); a
 * coach reply as text on the left, with its exercise cards and, once stored, a way to say it helped.
 */
@Composable
internal fun MessageRow(
    message: DisplayMessage,
    exercises: Map<String, ExerciseCard>,
    onExercise: (slug: String) -> Unit,
    onRate: (helpful: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (message.role) {
        Role.User -> UserMessage(message, modifier)
        Role.Coach -> CoachMessage(message, exercises, onExercise, onRate, modifier)
    }
}

@Composable
private fun UserMessage(message: DisplayMessage, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(start = 48.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        message.attachments.forEach { AttachmentChip(it) }
        if (message.text.isNotEmpty()) {
            SelectionContainer {
                Text(
                    message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = KhepriTheme.colors.foreground,
                    modifier =
                        Modifier.background(
                                KhepriTheme.colors.signal.copy(alpha = BUBBLE_ALPHA),
                                RoundedCornerShape(18.dp),
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun CoachMessage(
    message: DisplayMessage,
    exercises: Map<String, ExerciseCard>,
    onExercise: (String) -> Unit,
    onRate: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (message.text.isEmpty() && message.streaming) {
            TypingIndicator()
        } else {
            val link = KhepriTheme.colors.signal
            val code = KhepriTheme.colors.muted
            val shown = remember(message.text, link, code) { inlineMarkdown(message.text, link, code) }
            SelectionContainer {
                Text(
                    shown,
                    style =
                        MaterialTheme.typography.bodyLarge.copy(
                            lineHeightStyle =
                                LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)
                        ),
                    color = KhepriTheme.colors.foreground,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        message.exercises.forEach { slug ->
            ExerciseCardRow(slug, exercises[slug], onOpen = { onExercise(slug) })
        }
        if (message.stored && !message.streaming) HelpfulControl(message.helpful, onRate)
    }
}

@Composable
private fun HelpfulControl(helpful: Boolean?, onRate: (Boolean) -> Unit) {
    val haptics = LocalHapticFeedback.current
    val muted = KhepriTheme.colors.mutedForeground
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(true, false).forEach { up ->
            val chosen = helpful == up
            IconToggleButton(
                checked = chosen,
                onCheckedChange = {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onRate(up)
                },
                modifier = Modifier.testTag(if (up) "rate-helpful" else "rate-not-helpful"),
            ) {
                val icon =
                    when {
                        up && chosen -> CoachR.drawable.ic_thumb_up_filled
                        up -> CoachR.drawable.ic_thumb_up
                        chosen -> CoachR.drawable.ic_thumb_down_filled
                        else -> CoachR.drawable.ic_thumb_down
                    }
                Icon(
                    painterResource(icon),
                    contentDescription = stringResource(if (up) R.string.helpful else R.string.not_helpful),
                    tint = muted,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

/** The connection dropped mid-reply and the server is still writing it. */
@Composable
internal fun StillThinkingRow(modifier: Modifier = Modifier) {
    val spoken = stringResource(R.string.your_coach_is_still_thinking)
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TypingIndicator()
        Text(
            stringResource(R.string.still_thinking),
            style = MaterialTheme.typography.bodyMedium,
            color = KhepriTheme.colors.mutedForeground,
        )
    }
}

/** Three dots that brighten in turn (one still row under reduced motion). */
@Composable
private fun TypingIndicator() {
    val reduceMotion = LocalReduceMotion.current
    val spoken = stringResource(R.string.coach_is_writing)
    val transition = rememberInfiniteTransition()
    Row(
        modifier =
            Modifier.padding(vertical = 8.dp).clearAndSetSemantics { contentDescription = spoken }.testTag("typing"),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        repeat(DOTS) { dot ->
            val alpha by
                transition.animateFloat(
                    initialValue = DOT_DIM,
                    targetValue = 1f,
                    animationSpec =
                        infiniteRepeatable(tween(DOT_MS, delayMillis = dot * DOT_STAGGER_MS), RepeatMode.Reverse),
                )
            Box(
                Modifier.size(7.dp)
                    .graphicsLayer { this.alpha = if (reduceMotion) 1f else alpha }
                    .background(KhepriTheme.colors.mutedForeground, CircleShape)
            )
        }
    }
}

@Preview
@Composable
private fun MessageRowPreview() {
    KhepriTheme {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            MessageRow(
                DisplayMessage(
                    "u1",
                    Role.User,
                    "How do I do a push-up?",
                    attachments = listOf(Attachment("m", true, "image/jpeg", "photo.jpg")),
                ),
                emptyMap(),
                onExercise = {},
                onRate = {},
            )
            MessageRow(
                DisplayMessage(
                    "c1",
                    Role.Coach,
                    "Hands under your **shoulders**, body *straight*.",
                    exercises = listOf("push-up"),
                    helpful = true,
                ),
                emptyMap(),
                onExercise = {},
                onRate = {},
            )
            MessageRow(
                DisplayMessage("c2", Role.Coach, "", streaming = true, stored = false),
                emptyMap(),
                onExercise = {},
                onRate = {},
            )
        }
    }
}
