package com.fernandocorreia.khepri.feature.crews.ui.space

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.ScreenAsk
import com.fernandocorreia.khepri.core.navigation.ui.ConsumeAsks
import com.fernandocorreia.khepri.core.ui.DialogAnswer
import com.fernandocorreia.khepri.core.ui.ErrorState
import com.fernandocorreia.khepri.core.ui.QuestionDialog
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.Segment
import com.fernandocorreia.khepri.core.ui.Segments
import com.fernandocorreia.khepri.feature.crews.ui.board.CrewBoardContent
import com.fernandocorreia.khepri.feature.crews.ui.board.CrewBoardViewModel
import com.fernandocorreia.khepri.feature.crews.ui.chat.ChannelEvent
import com.fernandocorreia.khepri.feature.crews.ui.chat.ChannelPane
import com.fernandocorreia.khepri.feature.crews.ui.chat.ErrorBanner
import com.fernandocorreia.khepri.feature.crews.ui.chat.MessageQuestion
import com.fernandocorreia.khepri.feature.crews.ui.chat.PinsSheet
import com.fernandocorreia.khepri.feature.crews.ui.chat.ReportSheet
import com.fernandocorreia.khepri.feature.crews.ui.chat.RulesSheet
import com.fernandocorreia.khepri.feature.crews.ui.components.previewChat
import com.fernandocorreia.khepri.feature.crews.ui.components.previewReader
import com.fernandocorreia.khepri.feature.crews.ui.components.previewSpace

/** One crew: its chat, one channel at a time, and the week's challenge. */
@Composable
fun CrewSpaceScreen(
    crewId: String,
    viewModel: CrewSpaceViewModel,
    board: CrewBoardViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isLeaving by board.leaving.collectAsStateWithLifecycle()
    ConsumeAsks(
        pick = { ask -> (ask as? ScreenAsk.SwitchChannel)?.takeIf { it.crewId.equals(crewId, ignoreCase = true) } }
    ) {
        viewModel.onEvent(CrewSpaceEvent.Reopened(it.channelId))
    }
    LifecycleStartEffect(viewModel) {
        viewModel.onEvent(CrewSpaceEvent.Started)
        onStopOrDispose { viewModel.onEvent(CrewSpaceEvent.Stopped) }
    }
    CrewSpaceContent(state, viewModel::onEvent, modifier) {
        // Read each time it comes to the front.
        val challenge by board.state.collectAsStateWithLifecycle()
        CrewBoardContent(challenge, board::onEvent)
        if (challenge.isGone && !state.isGone && !isLeaving) Gone { viewModel.onEvent(CrewSpaceEvent.Back) }
    }
    // The stream may tell of your own leaving before the server has answered it, which is no news.
    if (state.isGone && !isLeaving) Gone { viewModel.onEvent(CrewSpaceEvent.Back) }
}

@Composable
internal fun CrewSpaceContent(
    state: CrewSpaceUiState,
    onEvent: (CrewSpaceEvent) -> Unit,
    modifier: Modifier = Modifier,
    challenge: @Composable () -> Unit,
) {
    val onChannel = { event: ChannelEvent -> onEvent(CrewSpaceEvent.Channel(event)) }
    Scaffold(
        modifier = modifier.testTag("crew"),
        containerColor = KhepriTheme.colors.background,
        contentColor = KhepriTheme.colors.foreground,
        topBar = { CrewTopBar(state, onEvent) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
            Segments(
                listOf(
                    Segment(CrewHalf.Chat, stringResource(R.string.chat), "crew-chat"),
                    Segment(CrewHalf.Challenge, stringResource(R.string.challenge), "crew-challenge"),
                ),
                state.half,
                { onEvent(CrewSpaceEvent.Show(it)) },
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            when (state.half) {
                CrewHalf.Chat -> Chat(state, onEvent, onChannel)
                CrewHalf.Challenge -> challenge()
            }
        }
    }
    PinsSheet(state.chat, state.role, state.reader, onChannel)
    ReportSheet(state.chat, onChannel)
    RulesSheet(state.chat?.rules, onChannel)
    NotifySheet(state.notifying, state.reader.now, onEvent)
    state.chat?.question?.let { Question(it, onChannel) }
}

@Composable
private fun Chat(state: CrewSpaceUiState, onEvent: (CrewSpaceEvent) -> Unit, onChannel: (ChannelEvent) -> Unit) {
    val chat = state.chat
    Box(Modifier.fillMaxSize()) {
        when {
            chat != null -> ChannelPane(chat, state.channel?.name.orEmpty(), state.role, state.reader, onChannel)
            state.error != null ->
                ErrorState(
                    state.error,
                    onRetry = { onEvent(CrewSpaceEvent.Reload) },
                    title = stringResource(R.string.this_crew_did_not_load),
                )
            else ->
                CircularProgressIndicator(
                    Modifier.align(Alignment.Center).testTag("crew-loading"),
                    color = KhepriTheme.colors.signal,
                )
        }
        if (chat != null && chat.error == null) {
            state.error?.let { ErrorBanner(it, onDismiss = { onEvent(CrewSpaceEvent.ForgetError) }) }
        }
    }
}

@Composable
private fun Question(question: MessageQuestion, onEvent: (ChannelEvent) -> Unit) {
    val name = question.message.author?.name.orEmpty()
    val (title, yes) =
        when (question) {
            is MessageQuestion.Delete -> stringResource(R.string.delete_this_message) to R.string.delete
            is MessageQuestion.Block ->
                stringResource(R.string.block_x_you_wont_see_each_others, name) to R.string.block
        }
    QuestionDialog(
        title = title,
        text = null,
        onDismiss = { onEvent(ChannelEvent.No) },
        confirm = {
            DialogAnswer(stringResource(yes), "message-yes", { onEvent(ChannelEvent.Yes) }, destructive = true)
        },
        dismiss = { DialogAnswer(stringResource(R.string.cancel), "message-no", { onEvent(ChannelEvent.No) }) },
    )
}

@Composable
internal fun Gone(onOk: () -> Unit) {
    QuestionDialog(
        title = stringResource(R.string.youre_no_longer_in_this_crew),
        text = null,
        onDismiss = onOk,
        confirm = { DialogAnswer(stringResource(R.string.ok), "crew-gone", onOk) },
        dismiss = {},
    )
}

@Preview
@Composable
private fun CrewSpacePreview() {
    KhepriTheme {
        CrewSpaceContent(
            CrewSpaceUiState("", previewReader, space = previewSpace, chat = previewChat),
            onEvent = {},
        ) {}
    }
}
