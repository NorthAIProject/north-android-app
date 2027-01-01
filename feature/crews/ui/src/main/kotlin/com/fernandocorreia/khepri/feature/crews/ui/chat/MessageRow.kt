package com.fernandocorreia.khepri.feature.crews.ui.chat

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewMessage
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageAction
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageKind
import com.fernandocorreia.khepri.feature.crews.domain.model.ReactionCount
import com.fernandocorreia.khepri.feature.crews.ui.R as CrewsR
import com.fernandocorreia.khepri.feature.crews.ui.components.messageTime
import com.fernandocorreia.khepri.feature.crews.ui.components.previewMessages
import com.fernandocorreia.khepri.feature.crews.ui.components.previewReader
import java.time.ZonedDateTime
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** What the words of a message are set in from the edge by: the avatar and its gap. */
internal val WORDS_INSET = AVATAR + 10.dp

/**
 * One message of a channel (iOS `CrewMessageRow`). Touch and hold opens what can be done with it, a swipe towards the
 * end replies, and TalkBack has each of [actions] without either.
 */
@Composable
internal fun MessageRow(
    message: CrewMessage,
    actions: List<MessageAction>,
    now: ZonedDateTime,
    onEvent: (ChannelEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (message.kind) {
        MessageKind.System ->
            Text(
                message.body,
                modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = KhepriTheme.colors.mutedForeground,
                textAlign = TextAlign.Center,
            )
        MessageKind.Unknown ->
            Message(message, now, modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                Aside(stringResource(R.string.update_rumosol_to_see_this))
            }
        MessageKind.Text ->
            SwipeToReply(
                onReply =
                    if (MessageAction.Reply in actions) {
                        { onEvent(ChannelEvent.Act(MessageAction.Reply, message)) }
                    } else {
                        null
                    },
                modifier,
            ) {
                Said(message, actions, now, onEvent)
            }
    }
}

@Composable
private fun Said(
    message: CrewMessage,
    actions: List<MessageAction>,
    now: ZonedDateTime,
    onEvent: (ChannelEvent) -> Unit,
) {
    val colors = KhepriTheme.colors
    val spoken = actions.map { action ->
        CustomAccessibilityAction(actionLabel(action, message)) {
            // Reacting takes one more choice, and copying is the menu's: both are a tap away in it.
            val isInMenu = action == MessageAction.React || action == MessageAction.Copy
            onEvent(if (isInMenu) ChannelEvent.OpenMenu(message) else ChannelEvent.Act(action, message))
            true
        }
    }
    Column(
        Modifier.fillMaxWidth()
            .background(if (message.mentionsMe) colors.signal.copy(alpha = MENTION_TINT) else Color.Transparent)
            .held(if (actions.isEmpty()) null else ({ onEvent(ChannelEvent.OpenMenu(message)) }))
            .semantics(mergeDescendants = true) { customActions = spoken }
            .testTag("message-${message.seq}")
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        message.replyTo?.let { Quote(it, Modifier.padding(start = WORDS_INSET)) }
        Message(message, now) {
            MessageWords(message)
            if (!message.isDeleted && message.reactions.isNotEmpty()) {
                FlowRow(
                    Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    message.reactions.forEach { count ->
                        ReactionPill(count) { onEvent(ChannelEvent.React(count.reaction, message)) }
                    }
                }
            }
        }
    }
}

/** Who said it and when, over [words]. */
@Composable
private fun Message(
    message: CrewMessage,
    now: ZonedDateTime,
    modifier: Modifier = Modifier,
    words: @Composable () -> Unit,
) {
    val name = message.author?.name.orEmpty()
    Row(modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
        Avatar(name)
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                message.sentAt?.let { Small(messageTime(it, now)) }
                if (message.isPinned) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painterResource(CrewsR.drawable.ic_pin),
                            contentDescription = null,
                            Modifier.size(12.dp),
                            tint = KhepriTheme.colors.mutedForeground,
                        )
                        Small(stringResource(R.string.pinned))
                    }
                }
            }
            words()
        }
    }
}

@Composable
internal fun Small(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodySmall, color = KhepriTheme.colors.mutedForeground)
}

/** A reaction and how many gave it, marked when you did; a tap gives or takes back yours. */
@Composable
private fun ReactionPill(count: ReactionCount, onToggle: () -> Unit) {
    val colors = KhepriTheme.colors
    Row(
        Modifier.clip(CircleShape)
            .background(if (count.isMine) colors.signal.copy(alpha = MINE_TINT) else colors.muted)
            .border(1.dp, if (count.isMine) colors.signal else Color.Transparent, CircleShape)
            .clickable(role = Role.Button, onClick = onToggle)
            .semantics { selected = count.isMine }
            .testTag("reaction-${count.reaction.key}")
            .padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(count.reaction.glyph, style = MaterialTheme.typography.bodySmall)
        Text(count.count.toString(), style = MaterialTheme.typography.bodySmall)
    }
}

/** Touch and hold, without the tap a clickable row would promise. */
@Composable
private fun Modifier.held(onHold: (() -> Unit)?): Modifier {
    val haptics = LocalHapticFeedback.current
    val hold by rememberUpdatedState(onHold)
    if (onHold == null) return this
    return pointerInput(Unit) {
        detectTapGestures(
            onLongPress = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                hold?.invoke()
            }
        )
    }
}

/** [content] follows a sideways drag to its end, over the mark of a reply, and replies once it was far enough. */
@Composable
private fun SwipeToReply(onReply: (() -> Unit)?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val far = with(LocalDensity.current) { REPLY_DISTANCE.toPx() }
    val drag = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val state = rememberDraggableState { delta ->
        val from = drag.value
        val to = (from + delta).coerceIn(0f, far * OVERDRAG)
        if (from < far && to >= far) haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
        scope.launch { drag.snapTo(to) }
    }
    Box(
        modifier.draggable(
            state,
            Orientation.Horizontal,
            enabled = onReply != null,
            onDragStopped = {
                if (drag.value >= far) onReply?.invoke()
                drag.animateTo(0f)
            },
        )
    ) {
        Icon(
            painterResource(CrewsR.drawable.ic_reply),
            contentDescription = null,
            Modifier.align(Alignment.CenterStart).padding(start = 16.dp).alpha((drag.value / far).coerceAtMost(1f)),
            tint = if (drag.value >= far) KhepriTheme.colors.signal else KhepriTheme.colors.mutedForeground,
        )
        Box(Modifier.offset { IntOffset(drag.value.roundToInt(), 0) }) { content() }
    }
}

private val REPLY_DISTANCE = 60.dp
private const val OVERDRAG = 1.3f
private const val MENTION_TINT = 0.08f
private const val MINE_TINT = 0.18f

@Preview
@Composable
private fun MessageRowPreview() {
    KhepriTheme { Column { previewMessages.forEach { MessageRow(it, emptyList(), previewReader.now, onEvent = {}) } } }
}
