package com.fernandocorreia.khepri.feature.coach.ui.thread

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.MessageField
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SendButton
import com.fernandocorreia.khepri.feature.coach.ui.R as CoachR

/**
 * The message field (iOS `ChatComposer`): attach, a field of one to six lines, and Send, or Stop while a reply runs.
 * The file the next message carries shows above it. Dictation comes in Phase 4.
 */
@Composable
internal fun ThreadComposer(
    state: ThreadUiState,
    onEvent: (ThreadEvent) -> Unit,
    onAttach: () -> Unit,
    onFocus: (focused: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier.fillMaxWidth().background(KhepriTheme.colors.surface).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (state.uploading || state.attachment != null || state.attachmentError != null) {
            PendingAttachmentBar(state, onRemove = { onEvent(ThreadEvent.RemoveAttachment) })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            IconButton(onClick = onAttach, modifier = Modifier.testTag("attach")) {
                Icon(
                    painterResource(CoachR.drawable.ic_attach),
                    contentDescription = stringResource(R.string.attach_a_file_or_photo),
                    tint = KhepriTheme.colors.signal,
                )
            }
            MessageField(
                text = state.composer,
                onText = { onEvent(ThreadEvent.ComposerChanged(it)) },
                placeholder = stringResource(R.string.message_your_coach),
                modifier = Modifier.weight(1f).onFocusChanged { onFocus(it.isFocused) },
            )
            SendOrStop(
                replying = state.phase == ThreadPhase.Replying,
                canSend = state.canSendMessage,
                onSend = { onEvent(ThreadEvent.Send) },
                onStop = { onEvent(ThreadEvent.Stop) },
            )
        }
    }
}

/** Send, or Stop while a reply runs. */
@Composable
internal fun SendOrStop(
    replying: Boolean,
    canSend: Boolean,
    onSend: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (replying) {
        FilledIconButton(
            onClick = onStop,
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = KhepriTheme.colors.foreground),
            modifier = modifier.testTag("stop"),
        ) {
            Icon(
                painterResource(CoachR.drawable.ic_stop),
                contentDescription = stringResource(R.string.stop),
                tint = KhepriTheme.colors.background,
                modifier = Modifier.size(18.dp),
            )
        }
    } else {
        SendButton(canSend, onSend, modifier)
    }
}

@Preview
@Composable
private fun ThreadComposerPreview() {
    KhepriTheme {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ThreadComposer(ThreadUiState(phase = ThreadPhase.Ready), onEvent = {}, onAttach = {}, onFocus = {})
            ThreadComposer(
                ThreadUiState(phase = ThreadPhase.Replying, composer = "And for the legs?"),
                onEvent = {},
                onAttach = {},
                onFocus = {},
            )
        }
    }
}
