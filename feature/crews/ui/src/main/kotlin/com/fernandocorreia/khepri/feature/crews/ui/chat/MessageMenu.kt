package com.fernandocorreia.khepri.feature.crews.ui.chat

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewMessage
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageAction
import com.fernandocorreia.khepri.feature.crews.domain.model.Reaction
import com.fernandocorreia.khepri.feature.crews.ui.R as CrewsR
import com.fernandocorreia.khepri.feature.crews.ui.components.CrewSheet
import com.fernandocorreia.khepri.feature.crews.ui.components.previewMessages
import kotlinx.coroutines.launch

/** What can be done with [message], from below: iOS's context menu. */
@Composable
internal fun MessageMenuSheet(
    message: CrewMessage?,
    actionsOf: (CrewMessage) -> List<MessageAction>,
    onEvent: (ChannelEvent) -> Unit,
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    CrewSheet(message, message?.author?.name.orEmpty(), onClose = { onEvent(ChannelEvent.CloseMenu) }) { shown ->
        val onMenuEvent = { event: ChannelEvent ->
            if (event is ChannelEvent.Act && event.action == MessageAction.Copy) {
                scope.launch { clipboard.copy(shown.body) }
            }
            onEvent(event)
            if (event is ChannelEvent.React) onEvent(ChannelEvent.CloseMenu)
        }
        MessageMenu(shown, actionsOf(shown), onMenuEvent)
    }
}

@Composable
internal fun MessageMenu(
    message: CrewMessage,
    actions: List<MessageAction>,
    onEvent: (ChannelEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .testTag("message-menu")
            .verticalScroll(rememberScrollState())
            .padding(horizontal = KhepriTheme.spacing.lg)
            .padding(bottom = KhepriTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
    ) {
        Words(message.body, maxLines = 2)
        if (MessageAction.React in actions) Reactions(message, onEvent)
        GroupedSection {
            (actions - MessageAction.React).forEach { action ->
                val isAway = action == MessageAction.Delete || action == MessageAction.Block
                NavigationRow(
                    actionLabel(action, message),
                    { onEvent(ChannelEvent.Act(action, message)) },
                    Modifier.testTag("message-${action.name.lowercase()}"),
                    icon = painterResource(action.icon()),
                    chevron = false,
                    tint = if (isAway) KhepriTheme.colors.destructive else KhepriTheme.colors.foreground,
                    iconTint = if (isAway) KhepriTheme.colors.destructive else KhepriTheme.colors.signal,
                )
            }
        }
    }
}

/** All of them, in rows of four, as large as they are easy to hit. */
@Composable
private fun Reactions(message: CrewMessage, onEvent: (ChannelEvent) -> Unit) {
    val mine = message.reactions.filter { it.isMine }.map { it.reaction }
    val react = stringResource(R.string.react)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Reaction.entries.chunked(REACTIONS_IN_ROW).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { reaction ->
                    val isMine = reaction in mine
                    val colors = KhepriTheme.colors
                    Box(
                        Modifier.weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(KhepriTheme.radii.medium))
                            .background(if (isMine) colors.signal.copy(alpha = MINE_TINT) else colors.surface)
                            .clickable(role = Role.Button) { onEvent(ChannelEvent.React(reaction, message)) }
                            .semantics {
                                selected = isMine
                                contentDescription = "$react ${reaction.glyph}"
                            }
                            .testTag("react-${reaction.key}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(reaction.glyph, style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
        }
    }
}

@Composable
internal fun actionLabel(action: MessageAction, message: CrewMessage): String =
    when (action) {
        MessageAction.React -> stringResource(R.string.react)
        MessageAction.Reply -> stringResource(R.string.reply)
        MessageAction.Copy -> stringResource(R.string.copy)
        MessageAction.Edit -> stringResource(R.string.edit)
        MessageAction.Pin -> stringResource(R.string.pin)
        MessageAction.Unpin -> stringResource(R.string.unpin)
        MessageAction.Delete -> stringResource(R.string.delete)
        MessageAction.Report -> stringResource(R.string.report)
        MessageAction.Block -> stringResource(R.string.block_x, message.author?.name.orEmpty())
    }

@DrawableRes
private fun MessageAction.icon(): Int =
    when (this) {
        MessageAction.React,
        MessageAction.Reply -> CrewsR.drawable.ic_reply
        MessageAction.Copy -> CrewsR.drawable.ic_copy
        MessageAction.Edit -> R.drawable.ic_edit
        MessageAction.Pin -> CrewsR.drawable.ic_pin
        MessageAction.Unpin -> CrewsR.drawable.ic_unpin
        MessageAction.Delete -> R.drawable.ic_delete
        MessageAction.Report -> CrewsR.drawable.ic_bubble_error
        MessageAction.Block -> CrewsR.drawable.ic_hand
    }

private const val REACTIONS_IN_ROW = 4
private const val MINE_TINT = 0.18f

@Preview
@Composable
private fun MessageMenuPreview() {
    KhepriTheme { MessageMenu(previewMessages.first(), MessageAction.entries, onEvent = {}) }
}
