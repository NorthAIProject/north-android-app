package com.fernandocorreia.khepri.feature.crews.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.ErrorState
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewMessage
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewRole
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageAction
import com.fernandocorreia.khepri.feature.crews.domain.model.actions
import com.fernandocorreia.khepri.feature.crews.ui.R as CrewsR
import com.fernandocorreia.khepri.feature.crews.ui.components.previewChat
import com.fernandocorreia.khepri.feature.crews.ui.components.previewReader
import com.fernandocorreia.khepri.feature.crews.ui.space.Reader

/** An open channel: its messages, what is on its way, and the composer. */
@Composable
internal fun ChannelPane(
    chat: ChannelUiState,
    channelName: String,
    role: CrewRole,
    reader: Reader,
    onEvent: (ChannelEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val actionsOf = { message: CrewMessage ->
        // What was stored may be hidden or changed by now: it can be read, and no more, until the server has answered.
        if (chat.feed.isLoaded) message.actions(reader.id, role) else emptyList()
    }
    Column(modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Messages(chat, reader, actionsOf, onEvent)
            if (chat.isEmpty) Nothing(chat, onEvent)
            else chat.error?.let { ErrorBanner(it, onDismiss = { onEvent(ChannelEvent.ForgetError) }) }
        }
        ChannelComposer(chat.composer, channelName, onEvent)
    }
    MessageMenuSheet(chat.menu, actionsOf, onEvent)
}

/** Newest at the bottom: the list is laid out in reverse, so it stays there as a row grows or the keyboard opens. */
@Composable
private fun Messages(
    chat: ChannelUiState,
    reader: Reader,
    actionsOf: (CrewMessage) -> List<MessageAction>,
    onEvent: (ChannelEvent) -> Unit,
) {
    val list = rememberLazyListState()
    val newest = chat.feed.messages.lastOrNull()
    FollowEnd(list, ChannelEnd(newest?.seq ?: 0, newest?.author?.id == reader.id, chat.outgoing.size))
    val tolerance = endTolerance()
    val isAtEnd by remember(list, tolerance) { derivedStateOf { list.isAtEnd(tolerance) } }
    val send by rememberUpdatedState(onEvent)
    // Read is what somebody had in front of them: the app, this channel, and its end.
    LifecycleStartEffect(isAtEnd, chat.feed.reached, chat.feed.isLoaded) {
        if (isAtEnd && chat.feed.reached > 0 && chat.feed.isLoaded) send(ChannelEvent.SeenNewest)
        onStopOrDispose {}
    }
    LazyColumn(
        Modifier.fillMaxSize().testTag("channel-messages"),
        state = list,
        contentPadding = PaddingValues(vertical = 8.dp),
        reverseLayout = true,
        verticalArrangement = Arrangement.Bottom,
    ) {
        items(chat.outgoing.asReversed(), key = { "outgoing-${it.id}" }) { OutgoingRow(it, onEvent) }
        items(chat.feed.messages.asReversed(), key = { it.id }) {
            MessageRow(it, actionsOf(it), reader.now, onEvent)
        }
        if (chat.feed.hasOlder) {
            item(key = "older") {
                TextButton(
                    { onEvent(ChannelEvent.LoadOlder) },
                    Modifier.fillMaxWidth().testTag("load-older"),
                    enabled = !chat.feed.isLoadingOlder,
                ) {
                    Text(stringResource(R.string.load_older_messages))
                }
            }
        }
    }
}

/** An empty channel, or why there is nothing to see yet. */
@Composable
private fun Nothing(chat: ChannelUiState, onEvent: (ChannelEvent) -> Unit) {
    val error = chat.error
    when {
        error != null -> ErrorState(error, onRetry = { onEvent(ChannelEvent.Reload) })
        chat.feed.isLoaded -> NoMessages()
        else ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(Modifier.testTag("channel-loading"), color = KhepriTheme.colors.signal)
            }
    }
}

@Composable
private fun NoMessages() {
    Column(
        Modifier.fillMaxSize().padding(32.dp).testTag("channel-empty"),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painterResource(CrewsR.drawable.ic_bubble),
            contentDescription = null,
            Modifier.size(40.dp),
            tint = KhepriTheme.colors.mutedForeground,
        )
        Text(
            stringResource(R.string.no_messages_yet),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.say_something_to_get_it_going),
            style = MaterialTheme.typography.bodyMedium,
            color = KhepriTheme.colors.mutedForeground,
            textAlign = TextAlign.Center,
        )
    }
}

/** What went wrong, over what is still there, until it is put away. */
@Composable
internal fun ErrorBanner(error: AppError, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .background(KhepriTheme.colors.card, RoundedCornerShape(KhepriTheme.radii.medium))
            .padding(start = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ErrorLine(error, "crew-error", Modifier.weight(1f).padding(vertical = 8.dp))
        IconButton(onDismiss, Modifier.testTag("crew-error-dismiss")) {
            Icon(painterResource(CrewsR.drawable.ic_close), stringResource(R.string.dismiss))
        }
    }
}

@Preview
@Composable
private fun ChannelPanePreview() {
    KhepriTheme { ChannelPane(previewChat, "general", CrewRole.Member, previewReader, onEvent = {}) }
}
