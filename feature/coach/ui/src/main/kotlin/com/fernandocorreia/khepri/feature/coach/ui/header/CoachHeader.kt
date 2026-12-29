package com.fernandocorreia.khepri.feature.coach.ui.header

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.KhepriEmblem
import com.fernandocorreia.khepri.core.designsystem.component.ribbonRing
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.tour.TourStep
import com.fernandocorreia.khepri.core.navigation.tour.tourAnchor
import com.fernandocorreia.khepri.core.ui.LocalReduceMotion
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.ShrinkingText
import com.fernandocorreia.khepri.feature.coach.ui.thread.ThreadPhase

/**
 * The coach's header (iOS `CoachHeader`, after Loci's Muse chat): Khepri's mark in a circle with a ring for its mood, a
 * pill naming it and saying what it is doing, a circle button on the left and a "New chat" pill on the right (a tap
 * starts a conversation; a long press, or the accessibility action, offers a reflection too).
 *
 * It draws its own scrim in [canvas], solid behind the header and fading out just below it, so the conversation scrolls
 * under it without a blur. Place it over the content, after the status bar inset. [onNew] is null where no conversation
 * can be started; only the list's header [anchorsTour], so a pushed thread never offers the guided tour a second
 * anchor.
 */
@Composable
fun CoachHeader(
    activity: CoachActivity,
    leading: HeaderLeading,
    onLeading: () -> Unit,
    onNew: ((reflection: Boolean) -> Unit)?,
    newMenu: Boolean,
    onNewMenu: (open: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    canvas: Color = KhepriTheme.colors.background,
    newTag: String = "new-conversation",
    anchorsTour: Boolean = false,
) {
    Box(
        modifier = modifier.fillMaxWidth().drawBehind { scrim(canvas) }.padding(bottom = 8.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LeadingButton(leading, onLeading)
            Spacer(Modifier.weight(1f))
            onNew?.let {
                NewChatPill(
                    it,
                    newMenu,
                    onNewMenu,
                    newTag,
                    if (anchorsTour) Modifier.tourAnchor(TourStep.Coach) else Modifier,
                )
            }
        }
        Column(
            modifier = Modifier.padding(horizontal = 64.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CoachAvatar(activity.mood)
            Identity(activity)
        }
    }
}

private val AvatarSize = 110.dp
private val ButtonSize = 40.dp

/** The mark's share of its plate: 70 dp on the header's 110. */
private const val MARK_SHARE = 70f / 110f

/** The room beside the avatar: half the width left of the 120 dp around the mark, less the edge padding. */
private val PillMaxWidth = 104.dp

/**
 * From 14 sp down to 4, in whole steps so it can stay at 14: at the largest text the longest label still fits whole, at
 * the size it has by default.
 */
private const val PILL_MIN_SHRINK = 4f / 14f
private val FadeHeight = 24.dp
private val RingWidth = 3.dp
private val RingInset = 5.dp
private const val TURN_MS = 1_400
private const val ARC_SWEEP = 115f
private const val FULL_TURN = 360f
private const val TRACK_ALPHA = 0.18f
private const val LISTENING_ALPHA = 0.45f
private const val POP_SCALE = 1.06f
private const val FADE_MS = 200

/** Solid canvas behind the header, then a short fade to clear below it; never behind it (the pills are translucent). */
private fun DrawScope.scrim(canvas: Color) {
    drawRect(canvas)
    drawRect(
        Brush.verticalGradient(
            listOf(canvas, canvas.copy(alpha = 0f)),
            startY = size.height,
            endY = size.height + FadeHeight.toPx(),
        ),
        topLeft = Offset(0f, size.height),
        size = Size(size.width, FadeHeight.toPx()),
    )
}

/** Pills, the circle button and the mark's plate: a fill that reads on both the plain and the grouped background. */
@Composable private fun pill(): Color = KhepriTheme.colors.muted

@Composable
private fun LeadingButton(leading: HeaderLeading, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(ButtonSize).background(pill(), CircleShape).testTag("coach-leading"),
    ) {
        Icon(
            painterResource(leading.icon),
            contentDescription = stringResource(leading.label),
            tint = KhepriTheme.colors.foreground,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NewChatPill(
    onNew: (Boolean) -> Unit,
    menu: Boolean,
    onMenu: (Boolean) -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val reflection = stringResource(R.string.new_reflection)
    Box(modifier) {
        Box(
            modifier =
                Modifier.widthIn(max = PillMaxWidth)
                    .clip(CircleShape)
                    .background(pill())
                    .combinedClickable(onClick = { onNew(false) }, onLongClick = { onMenu(true) })
                    .semantics {
                        role = Role.Button
                        customActions = listOf(CustomAccessibilityAction(reflection) { onNew(true).let { true } })
                    }
                    .heightIn(min = ButtonSize)
                    .padding(horizontal = 16.dp)
                    .testTag(tag),
            contentAlignment = Alignment.Center,
        ) {
            // Shrinks before it reaches the mark: the pill has the space beside the avatar only.
            ShrinkingText(
                stringResource(R.string.new_chat),
                style = MaterialTheme.typography.bodyMedium,
                color = KhepriTheme.colors.foreground,
                minShrink = PILL_MIN_SHRINK,
            )
        }
        DropdownMenu(expanded = menu, onDismissRequest = { onMenu(false) }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.new_conversation)) },
                onClick = {
                    onMenu(false)
                    onNew(false)
                },
            )
            DropdownMenuItem(
                text = { Text(reflection) },
                onClick = {
                    onMenu(false)
                    onNew(true)
                },
            )
        }
    }
}

@Composable
private fun Identity(activity: CoachActivity) {
    val reduceMotion = LocalReduceMotion.current
    val name = stringResource(R.string.brand_name)
    val status = stringResource(activity.status)
    Column(
        modifier =
            Modifier.testTag("coach-header")
                .clip(CircleShape)
                .background(pill())
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clearAndSetSemantics {
                    heading()
                    contentDescription = "$name, $status"
                },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Text(
            name,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = KhepriTheme.colors.foreground,
        )
        AnimatedContent(
            targetState = activity.status,
            transitionSpec = {
                if (reduceMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                else fadeIn(tween(FADE_MS)) togetherWith fadeOut(tween(FADE_MS))
            },
        ) { shown ->
            Text(
                stringResource(shown),
                style = MaterialTheme.typography.bodySmall,
                color = KhepriTheme.colors.mutedForeground,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}

/** Khepri's mark: the same art in every state, with a ring for the mood. It never floats; finishing earns one pop. */
@Composable
internal fun CoachAvatar(mood: CoachMood, size: Dp = AvatarSize) {
    val reduceMotion = LocalReduceMotion.current
    val pop = remember { Animatable(1f) }
    LaunchedEffect(mood) {
        if (mood == CoachMood.Celebrating && !reduceMotion) {
            val bounce =
                spring<Float>(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
            pop.animateTo(POP_SCALE, bounce)
            pop.animateTo(1f, bounce)
        }
    }
    Box(modifier = Modifier.size(size + RingInset * 2).scale(pop.value), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier.size(size).clip(CircleShape).background(pill()),
            contentAlignment = Alignment.Center,
        ) {
            // The mark carries fixed brand colour; never tint it.
            KhepriEmblem(size = size * MARK_SHARE)
        }
        CoachRing(mood, Modifier.size(size + RingInset * 2))
    }
}

/**
 * The ring around the mark, in the coach's colour. Working: an arc going round once every 1.4 s (a full ring under
 * reduced motion). Listening: a faint full ring. Celebrating: a full ring. Idle: the logo's ribbon.
 */
@Composable
private fun CoachRing(mood: CoachMood, modifier: Modifier = Modifier) {
    val reduceMotion = LocalReduceMotion.current
    val agent = KhepriTheme.colors.agent
    Crossfade(targetState = mood, animationSpec = tween(if (reduceMotion) 0 else FADE_MS)) {
        when (it) {
            CoachMood.Idle -> Box(modifier.ribbonRing())
            CoachMood.Listening -> FullRing(agent.copy(alpha = LISTENING_ALPHA), modifier)
            CoachMood.Celebrating -> FullRing(agent, modifier)
            CoachMood.Working -> if (reduceMotion) FullRing(agent, modifier) else SpinningArc(agent, modifier)
        }
    }
}

@Composable
private fun FullRing(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val width = RingWidth.toPx()
        drawCircle(color, radius = (size.minDimension - width) / 2, style = Stroke(width))
    }
}

@Composable
private fun SpinningArc(color: Color, modifier: Modifier = Modifier) {
    val turn by
        rememberInfiniteTransition()
            .animateFloat(0f, FULL_TURN, infiniteRepeatable(tween(TURN_MS, easing = LinearEasing)))
    Canvas(modifier) {
        val width = RingWidth.toPx()
        val inset = width / 2
        val arcSize = Size(size.width - width, size.height - width)
        drawCircle(color.copy(alpha = TRACK_ALPHA), radius = (size.minDimension - width) / 2, style = Stroke(width))
        rotate(turn) {
            drawArc(
                Brush.sweepGradient(0f to color.copy(alpha = 0f), ARC_SWEEP / FULL_TURN to color),
                startAngle = 0f,
                sweepAngle = ARC_SWEEP,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width, cap = StrokeCap.Round),
            )
        }
    }
}

@Preview
@Composable
private fun CoachHeaderPreview() {
    KhepriTheme {
        Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
            CoachHeader(
                CoachActivity.Ready,
                HeaderLeading.Conversations,
                onLeading = {},
                onNew = {},
                newMenu = false,
                onNewMenu = {},
            )
            CoachHeader(
                CoachActivity.resolve(ThreadPhase.Replying),
                HeaderLeading.Back,
                onLeading = {},
                onNew = {},
                newMenu = false,
                onNewMenu = {},
            )
            CoachHeader(
                CoachActivity.resolve(ThreadPhase.Ready, done = true),
                HeaderLeading.Back,
                onLeading = {},
                onNew = {},
                newMenu = false,
                onNewMenu = {},
            )
            CoachHeader(
                CoachActivity.resolve(ThreadPhase.Ready, awaitingApproval = true),
                HeaderLeading.Back,
                onLeading = {},
                onNew = {},
                newMenu = false,
                onNewMenu = {},
            )
        }
    }
}
