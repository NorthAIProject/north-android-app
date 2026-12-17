package com.fernandocorreia.khepri.feature.coach.ui.quick

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.ShrinkingText
import com.fernandocorreia.khepri.feature.coach.ui.R as CoachR
import com.fernandocorreia.khepri.feature.coach.ui.header.CoachActivity
import com.fernandocorreia.khepri.feature.coach.ui.header.CoachAvatar
import com.fernandocorreia.khepri.feature.coach.ui.thread.MessageField
import com.fernandocorreia.khepri.feature.coach.ui.thread.ReplyError
import com.fernandocorreia.khepri.feature.coach.ui.thread.ReplyProblem
import com.fernandocorreia.khepri.feature.coach.ui.thread.ScrollToNewest
import com.fernandocorreia.khepri.feature.coach.ui.thread.SendButton
import com.fernandocorreia.khepri.feature.coach.ui.thread.threadRows

/** How much of the height the conversation may take before it scrolls. */
private const val MESSAGES_SHARE = 0.6f
private const val DIM = 0.35f
private const val DISABLED_ALPHA = 0.38f
private val CardMaxWidth = 560.dp

/**
 * iOS `QuickCoachOverlay`: a card at the bottom of the screen, above the keyboard, holding the conversation of this
 * visit and a field for more. A tap beside it closes it.
 */
@Composable
internal fun QuickCoachOverlay(
    state: QuickCoachUiState,
    onEvent: (QuickCoachEvent) -> Unit,
    onOpenChat: (id: String) -> Unit,
    onExercise: (slug: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = stringResource(R.string.ask_your_coach)
    Box(modifier.fillMaxSize()) {
        // TalkBack closes it with Close, Back or the dismiss action instead.
        Box(
            Modifier.fillMaxSize()
                .background(Color.Black.copy(alpha = DIM))
                .pointerInput(onEvent) { detectTapGestures { onEvent(QuickCoachEvent.Close) } }
                .testTag("quick-coach-scrim")
        )
        BoxWithConstraints(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(8.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            val messagesMax = maxHeight * MESSAGES_SHARE
            Surface(
                modifier =
                    Modifier.widthIn(max = CardMaxWidth)
                        .fillMaxWidth()
                        // Touches on the card stay on it.
                        .pointerInput(Unit) { detectTapGestures {} }
                        .semantics {
                            paneTitle = title
                            dismiss { onEvent(QuickCoachEvent.Close).let { true } }
                        }
                        .testTag("quick-coach"),
                shape = RoundedCornerShape(28.dp),
                color = KhepriTheme.colors.card,
                contentColor = KhepriTheme.colors.foreground,
                shadowElevation = 12.dp,
            ) {
                Column {
                    Header(
                        state.activity,
                        state.conversationId,
                        state.canOpenChat,
                        onOpenChat,
                        onClose = { onEvent(QuickCoachEvent.Close) },
                    )
                    Messages(state, onEvent, onExercise, messagesMax, Modifier.weight(1f, fill = false))
                    Composer(state, onEvent)
                }
            }
        }
    }
}

@Composable
private fun Header(
    activity: CoachActivity,
    conversationId: String?,
    canOpenChat: Boolean,
    onOpenChat: (String) -> Unit,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoachAvatar(activity.mood, size = 36.dp)
        // Polite: with focus in the field, TalkBack still hears the coach start, ask and finish.
        Column(
            Modifier.weight(1f)
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
                .testTag("quick-coach-status")
        ) {
            Text(
                stringResource(R.string.brand_name),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            ShrinkingText(
                stringResource(activity.status),
                style = MaterialTheme.typography.bodySmall,
                color = KhepriTheme.colors.mutedForeground,
                fontWeight = null,
            )
        }
        conversationId?.let {
            HeaderButton(
                CoachR.drawable.ic_open_in_full,
                stringResource(R.string.open_in_chat),
                onClick = { onOpenChat(it) },
                enabled = canOpenChat,
                modifier = Modifier.testTag("quick-coach-open-chat"),
            )
        }
        HeaderButton(
            CoachR.drawable.ic_close,
            stringResource(R.string.close),
            onClick = onClose,
            modifier = Modifier.testTag("quick-coach-close"),
        )
    }
}

@Composable
private fun HeaderButton(
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    IconButton(onClick = onClick, modifier = modifier, enabled = enabled) {
        Icon(
            painterResource(icon),
            contentDescription = label,
            tint = KhepriTheme.colors.mutedForeground.copy(alpha = if (enabled) 1f else DISABLED_ALPHA),
            modifier = Modifier.size(20.dp),
        )
    }
}

/** Hugs a short answer and scrolls a long one. Laid out in reverse, so it stays on the newest row as a reply grows. */
@Composable
private fun Messages(
    state: QuickCoachUiState,
    onEvent: (QuickCoachEvent) -> Unit,
    onExercise: (String) -> Unit,
    maxHeight: Dp,
    modifier: Modifier = Modifier,
) {
    val list = rememberLazyListState()
    ScrollToNewest(state.thread, list)
    val haptics = LocalHapticFeedback.current
    val asking = state.thread?.pendingApproval?.messageId
    // iOS's warning tap: the coach waits for an answer.
    LaunchedEffect(asking) { if (asking != null) haptics.performHapticFeedback(HapticFeedbackType.Reject) }
    LazyColumn(
        state = list,
        reverseLayout = true,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.Bottom),
        modifier = modifier.fillMaxWidth().heightIn(max = maxHeight).testTag("quick-coach-messages"),
    ) {
        state.notice?.let { item(key = "notice") { ReplyError(ReplyProblem.Failed(it)) } }
        state.thread?.let { thread ->
            threadRows(thread, onExercise, onDecide = { onEvent(QuickCoachEvent.Decide(it)) }) { id, helpful ->
                onEvent(QuickCoachEvent.Rate(id, helpful))
            }
        }
        if (state.asksForWords) {
            item(key = "hint") {
                Text(
                    stringResource(R.string.ask_about_your_training_meals_or),
                    style = MaterialTheme.typography.bodyMedium,
                    color = KhepriTheme.colors.mutedForeground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun Composer(state: QuickCoachUiState, onEvent: (QuickCoachEvent) -> Unit) {
    val focus = remember { FocusRequester() }
    // Typing is the way in until speech comes (Phase 4).
    LaunchedEffect(Unit) { if (state.thread == null) focus.requestFocus() }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        MessageField(
            text = state.draft,
            onText = { onEvent(QuickCoachEvent.DraftChanged(it)) },
            modifier = Modifier.weight(1f).focusRequester(focus),
            placeholder = stringResource(R.string.ask_your_coach),
        )
        SendButton(
            replying = state.replying,
            canSend = state.canSend,
            onSend = { onEvent(QuickCoachEvent.Send) },
            onStop = { onEvent(QuickCoachEvent.Stop) },
        )
    }
}

@Preview
@Composable
private fun QuickCoachOverlayPreview() {
    KhepriTheme { QuickCoachOverlay(QuickCoachUiState(open = true), onEvent = {}, onOpenChat = {}, onExercise = {}) }
}
