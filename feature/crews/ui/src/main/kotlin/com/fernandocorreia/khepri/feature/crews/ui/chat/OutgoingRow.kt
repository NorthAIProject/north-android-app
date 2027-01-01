package com.fernandocorreia.khepri.feature.crews.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.crews.domain.model.Outgoing
import com.fernandocorreia.khepri.feature.crews.domain.model.SendProgress
import com.fernandocorreia.khepri.feature.crews.ui.components.named

/** A message on its way, dimmed. One that failed says why, and can be tried again or given up. */
@Composable
internal fun OutgoingRow(item: Outgoing, onEvent: (ChannelEvent) -> Unit, modifier: Modifier = Modifier) {
    val failure = item.progress as? SendProgress.Failed
    Column(
        modifier
            .fillMaxWidth()
            .testTag("outgoing")
            .padding(start = 16.dp + WORDS_INSET, end = 16.dp, top = 6.dp, bottom = 6.dp)
    ) {
        Words(item.body, Modifier.alpha(if (failure == null) ON_ITS_WAY else 1f))
        if (failure != null) {
            failure.error.shown()?.let { ErrorLine(it.named(), "outgoing-error") }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Answer(R.string.try_again, "outgoing-retry") { onEvent(ChannelEvent.Retry(item.id)) }
                Answer(R.string.discard, "outgoing-discard", isQuiet = true) {
                    onEvent(ChannelEvent.Discard(item.id))
                }
            }
        }
        if (item.progress == SendProgress.NeedsRules) {
            Answer(R.string.accept_the_crew_rules_to_post, "outgoing-rules") { onEvent(ChannelEvent.ShowRules) }
        }
    }
}

@Composable
private fun Answer(text: Int, tag: String, isQuiet: Boolean = false, onClick: () -> Unit) {
    TextButton(onClick, Modifier.testTag(tag)) {
        Text(
            stringResource(text),
            color = if (isQuiet) KhepriTheme.colors.mutedForeground else KhepriTheme.colors.signalText,
        )
    }
}

private const val ON_ITS_WAY = 0.5f

@Preview
@Composable
private fun OutgoingRowPreview() {
    KhepriTheme {
        Column {
            OutgoingRow(Outgoing("1", "On my way", null, SendProgress.Sending), onEvent = {})
            OutgoingRow(
                Outgoing("2", "Wait for me", null, SendProgress.Failed(AppError.Network(interrupted = false))),
                onEvent = {},
            )
        }
    }
}
