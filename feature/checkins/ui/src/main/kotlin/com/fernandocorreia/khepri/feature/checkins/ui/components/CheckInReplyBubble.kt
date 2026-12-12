package com.fernandocorreia.khepri.feature.checkins.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.LocalReduceMotion
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInReply

private const val DIMMED = 0.4f
private const val PULSE_MS = 900
private const val BAR_ALPHA = 0.18f

/**
 * iOS `CheckInReplyBubble`: the coach's note, or while it is written a placeholder drawn as grey bars that pulse (still
 * with reduce motion). Tapping a note opens the coach; the placeholder is not a button.
 */
@Composable
fun CheckInReplyBubble(reply: CheckInReply?, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val opens = stringResource(R.string.opens_the_coach)
    SurfaceCard(modifier.testTag("check-in-reply"), contentPadding = 0.dp) {
        Column(
            Modifier.fillMaxWidth()
                .clickable(enabled = reply != null, onClickLabel = opens, role = Role.Button, onClick = onOpen)
                .padding(KhepriTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs),
        ) {
            if (reply == null) {
                Placeholder(stringResource(R.string.check_in_reply_pending))
            } else {
                if (reply.isPattern) {
                    Text(
                        stringResource(R.string.pattern_unlocked).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = KhepriTheme.colors.signal,
                    )
                }
                Text(reply.text, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** iOS `.redacted(reason: .placeholder)`: the text's lines as rounded bars; TalkBack still reads the text. */
@Composable
private fun Placeholder(text: String) {
    val reduceMotion = LocalReduceMotion.current
    val alpha =
        if (reduceMotion) {
            1f
        } else {
            val pulse by
                rememberInfiniteTransition()
                    .animateFloat(
                        initialValue = 1f,
                        targetValue = DIMMED,
                        animationSpec =
                            infiniteRepeatable(tween(PULSE_MS, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                    )
            pulse
        }
    val bar = KhepriTheme.colors.mutedForeground.copy(alpha = BAR_ALPHA)
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = Color.Transparent,
        onTextLayout = { layout = it },
        modifier =
            Modifier.alpha(alpha).drawBehind {
                val lines = layout ?: return@drawBehind
                val inset = 2.dp.toPx()
                repeat(lines.lineCount) { line ->
                    val left = lines.getLineLeft(line)
                    val top = lines.getLineTop(line) + inset
                    drawRoundRect(
                        color = bar,
                        topLeft = Offset(left, top),
                        size = Size(lines.getLineRight(line) - left, lines.getLineBottom(line) - inset - top),
                        cornerRadius = CornerRadius(4.dp.toPx()),
                    )
                }
            },
    )
}

@Preview
@Composable
private fun CheckInReplyBubblePreview() {
    KhepriTheme { CheckInReplyBubble(CheckInReply("Sleep drives your mood more than training.", true), onOpen = {}) }
}

@Preview
@Composable
private fun CheckInReplyBubblePendingPreview() {
    KhepriTheme { CheckInReplyBubble(null, onOpen = {}) }
}
