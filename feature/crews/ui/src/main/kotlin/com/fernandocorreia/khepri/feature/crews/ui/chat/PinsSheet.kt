package com.fernandocorreia.khepri.feature.crews.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.ActionRow
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.DoneHeader
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.RowAction
import com.fernandocorreia.khepri.core.ui.Unread
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewMessage
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewRole
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageAction
import com.fernandocorreia.khepri.feature.crews.domain.model.moderation
import com.fernandocorreia.khepri.feature.crews.ui.components.CrewSheet
import com.fernandocorreia.khepri.feature.crews.ui.components.messageTime
import com.fernandocorreia.khepri.feature.crews.ui.components.previewMessages
import com.fernandocorreia.khepri.feature.crews.ui.components.previewReader
import com.fernandocorreia.khepri.feature.crews.ui.space.Reader

/** The open channel's pinned messages. Somebody else's can be reported, and its author blocked, as in the channel. */
@Composable
internal fun PinsSheet(chat: ChannelUiState?, role: CrewRole, reader: Reader, onEvent: (ChannelEvent) -> Unit) {
    val title = stringResource(R.string.pinned_messages)
    CrewSheet(chat?.pins, title, onClose = { onEvent(ChannelEvent.ClosePins) }) { pins ->
        Pins(pins, chat?.writeError, role, reader, onEvent)
    }
}

@Composable
internal fun Pins(
    pins: PinsState,
    writeError: AppError?,
    role: CrewRole,
    reader: Reader,
    onEvent: (ChannelEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().testTag("pins")) {
        DoneHeader(stringResource(R.string.pinned_messages), { onEvent(ChannelEvent.ClosePins) }, "pins-done")
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(KhepriTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
        ) {
            val messages = pins.messages
            if (messages == null) {
                Unread(pins.error, "pins-error", onRetry = { onEvent(ChannelEvent.ReloadPins) })
                return@Column
            }
            (writeError ?: pins.error)?.let { ErrorLine(it, "pins-error") }
            GroupedSection {
                if (messages.isEmpty()) {
                    ControlRow {
                        Text(
                            stringResource(R.string.nothing_pinned_yet),
                            Modifier.testTag("pins-empty"),
                            color = KhepriTheme.colors.mutedForeground,
                        )
                    }
                }
                messages.forEach { PinRow(it, role, reader, onEvent) }
            }
        }
    }
}

@Composable
private fun PinRow(message: CrewMessage, role: CrewRole, reader: Reader, onEvent: (ChannelEvent) -> Unit) {
    val name = message.author?.name.orEmpty()
    val actions =
        message.moderation(reader.id, role).map { action ->
            RowAction(
                actionLabel(action, message),
                null,
                "pin-${action.name.lowercase()}",
                destructive = action == MessageAction.Block,
            ) {
                onEvent(ChannelEvent.Act(action, message))
            }
        }
    ActionRow(name, actions, "pin-${message.seq}") {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                message.sentAt?.let { Small(messageTime(it, reader.now)) }
            }
            MessageWords(message)
        }
    }
}

@Preview
@Composable
private fun PinsPreview() {
    KhepriTheme { Pins(PinsState(previewMessages.subList(1, 3)), null, CrewRole.Member, previewReader, onEvent = {}) }
}
