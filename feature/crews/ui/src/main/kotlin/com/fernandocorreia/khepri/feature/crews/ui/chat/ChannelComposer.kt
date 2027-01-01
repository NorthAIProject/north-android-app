package com.fernandocorreia.khepri.feature.crews.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.MessageField
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SendButton
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageBody
import com.fernandocorreia.khepri.feature.crews.ui.R as CrewsR
import com.fernandocorreia.khepri.feature.crews.ui.components.previewMessages

/** Where a channel's messages are written, under what they answer or change. */
@Composable
internal fun ChannelComposer(
    state: ComposerState,
    channelName: String,
    onEvent: (ChannelEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focus = remember { FocusRequester() }
    WriteOn(state, focus)
    Column(
        modifier.fillMaxWidth().background(KhepriTheme.colors.surface).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        About(state, onEvent)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            MessageField(
                state.draft,
                { onEvent(ChannelEvent.Typed(it)) },
                placeholder = stringResource(R.string.message_x, channelName),
                Modifier.weight(1f).focusRequester(focus),
                capped = MessageBody::capped,
            )
            SendButton(state.canSend, { onEvent(ChannelEvent.Send) })
        }
    }
}

/** Replying and editing begin in the field, once the menu they were picked in has gone. */
@Composable
private fun WriteOn(state: ComposerState, focus: FocusRequester) {
    val about = (state.editing ?: state.replyTo)?.id
    val isInFront = LocalWindowInfo.current.isWindowFocused
    val keyboard = LocalSoftwareKeyboardController.current
    val done = remember { arrayOf<String?>(null) }
    LaunchedEffect(about, state.editing == null, isInFront) {
        val asked = about?.plus(state.editing == null)
        if (asked != null && isInFront && asked != done[0]) {
            focus.requestFocus()
            keyboard?.show()
        }
        if (asked == null || isInFront) done[0] = asked
    }
}

@Composable
private fun About(state: ComposerState, onEvent: (ChannelEvent) -> Unit) {
    val (icon, text, cancel) =
        when {
            state.editing != null ->
                Triple(
                    painterResource(R.drawable.ic_edit),
                    stringResource(R.string.edit),
                    stringResource(R.string.cancel),
                )
            state.replyTo != null ->
                Triple(
                    painterResource(CrewsR.drawable.ic_reply),
                    stringResource(R.string.replying_to_x, state.replyTo.author?.name.orEmpty()),
                    stringResource(R.string.cancel_reply),
                )
            else -> return
        }
    Row(
        Modifier.fillMaxWidth().testTag("composer-about"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, Modifier.size(18.dp), tint = KhepriTheme.colors.signal)
        Text(
            text,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        IconButton({ onEvent(ChannelEvent.PlainMessage) }, Modifier.testTag("composer-plain")) {
            Icon(painterResource(CrewsR.drawable.ic_cancel), cancel, tint = KhepriTheme.colors.mutedForeground)
        }
    }
}

@Preview
@Composable
private fun ChannelComposerPreview() {
    KhepriTheme { ChannelComposer(ComposerState("Me too", previewMessages[1]), "general", onEvent = {}) }
}
