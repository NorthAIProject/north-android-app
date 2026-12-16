package com.fernandocorreia.khepri.feature.coach.ui.list

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.ShrinkingText
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.relativeTime
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationKind
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationSummary
import com.fernandocorreia.khepri.feature.coach.ui.R as CoachR
import java.time.Instant

/**
 * A conversation's title and when it last moved. A swipe towards the start (past half its width, or a flick) or
 * TalkBack's Delete removes it.
 */
@Composable
internal fun ConversationRow(
    conversation: ConversationSummary,
    now: Instant,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(KhepriTheme.radii.medium)
    // Not saved with the list: a row that comes back would come back swiped away, and delete itself again.
    val swipe = remember { SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled) { width -> width / 2 } }
    SwipeToDismissBox(
        state = swipe,
        backgroundContent = { DeleteBackground() },
        modifier = modifier.clip(shape),
        enableDismissFromStartToEnd = false,
        onDismiss = { if (it == SwipeToDismissBoxValue.EndToStart) onDelete() },
    ) {
        val delete = stringResource(R.string.delete)
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .background(KhepriTheme.colors.surface)
                    .clickable(onClick = onOpen)
                    .semantics(mergeDescendants = true) {
                        customActions = listOf(CustomAccessibilityAction(delete) { onDelete().let { true } })
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("conversation-row"),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painterResource(
                    if (conversation.kind == ConversationKind.Reflection) CoachR.drawable.ic_sparkles
                    else CoachR.drawable.ic_bubble
                ),
                contentDescription = null,
                tint = KhepriTheme.colors.agent,
                modifier = Modifier.size(24.dp),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ShrinkingText(
                    conversation.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = KhepriTheme.colors.foreground,
                    fontWeight = null,
                    minShrink = TITLE_MIN_SHRINK,
                    maxLines = if (LocalDensity.current.fontScale >= TWO_LINE_SCALE) 2 else 1,
                )
                Text(
                    relativeTime(conversation.updatedAt, now, appLocale()),
                    style = MaterialTheme.typography.bodySmall,
                    color = KhepriTheme.colors.mutedForeground,
                )
            }
            Icon(
                painterResource(CoachR.drawable.ic_chevron_right),
                contentDescription = null,
                tint = KhepriTheme.colors.mutedForeground,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

private const val TWO_LINE_SCALE = 1.5f

/** From 16 sp down to 12, in whole steps so a title that fits stays at 16. */
private const val TITLE_MIN_SHRINK = 12f / 16f

@Composable
internal fun DeleteBackground() {
    Box(
        Modifier.fillMaxSize().background(KhepriTheme.colors.destructive).padding(horizontal = 24.dp),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Icon(
            painterResource(CoachR.drawable.ic_delete),
            contentDescription = null,
            tint = KhepriTheme.colors.surface,
            modifier = Modifier.size(24.dp),
        )
    }
}
