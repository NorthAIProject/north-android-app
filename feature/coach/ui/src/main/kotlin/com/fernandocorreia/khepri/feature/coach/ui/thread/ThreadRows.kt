package com.fernandocorreia.khepri.feature.coach.ui.thread

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.LocalReduceMotion
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.description
import com.fernandocorreia.khepri.feature.coach.ui.R as CoachR

/**
 * A conversation's rows for a list laid out in reverse, newest at the bottom: the messages, then under them an
 * approval, a reply still owed, the gentle note and a failed reply. The thread and the quick coach share them.
 */
internal fun LazyListScope.threadRows(
    state: ThreadUiState,
    onExercise: (slug: String) -> Unit,
    onDecide: (approve: Boolean) -> Unit,
    onRate: (messageId: String, helpful: Boolean) -> Unit,
) {
    // Bottom first: the rows under the messages, then the messages from the newest.
    state.replyError?.let { problem -> item(key = "error") { ReplyError(problem) } }
    if (state.replyNote) {
        item(key = "note") {
            Text(
                stringResource(R.string.your_coachs_reply_will_appear_here_when),
                style = MaterialTheme.typography.bodySmall,
                color = KhepriTheme.colors.mutedForeground,
            )
        }
    }
    if (state.awaitingReply && state.phase == ThreadPhase.Ready) item(key = "still") { StillThinkingRow() }
    state.pendingApproval?.let { approval ->
        item(key = "approval") {
            ApprovalCard(
                approval,
                // A cached approval waits for the thread to load: it is answered from the server's page only.
                busy = state.deciding || state.awaitingReply || state.phase != ThreadPhase.Ready,
                onDecide = onDecide,
            )
        }
    }
    items(state.messages.asReversed(), key = { it.id }) { message ->
        MessageRow(
            message,
            state.exercises,
            onExercise = onExercise,
            onRate = { helpful -> onRate(message.id, helpful) },
        )
    }
}

/** Brings the newest row into view as one is added, also one under the newest message. */
@Composable
internal fun ScrollToNewest(state: ThreadUiState?, list: LazyListState) {
    val reduceMotion = LocalReduceMotion.current
    LaunchedEffect(
        state?.messages?.lastOrNull()?.id,
        state?.pendingApproval,
        state?.replyError,
        state?.replyNote,
        state?.awaitingReply,
    ) {
        if (reduceMotion || state?.pendingApproval == null) list.scrollToItem(0) else list.animateScrollToItem(0)
    }
}

@Composable
internal fun ReplyError(problem: ReplyProblem) {
    val text =
        when (problem) {
            is ReplyProblem.Said -> problem.message
            is ReplyProblem.Failed -> problem.error.description()
        }
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.testTag("reply-error"),
    ) {
        Icon(
            painterResource(CoachR.drawable.ic_bubble_error),
            null,
            tint = KhepriTheme.colors.destructive,
            modifier = Modifier.size(18.dp),
        )
        Text(text, style = MaterialTheme.typography.bodyMedium, color = KhepriTheme.colors.destructive)
    }
}
