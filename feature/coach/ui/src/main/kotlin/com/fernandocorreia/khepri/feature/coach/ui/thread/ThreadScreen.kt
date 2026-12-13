package com.fernandocorreia.khepri.feature.coach.ui.thread

import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.CollectEffects
import com.fernandocorreia.khepri.core.ui.ErrorState
import com.fernandocorreia.khepri.core.ui.LocalReduceMotion
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.description
import com.fernandocorreia.khepri.core.ui.stalenessTime
import com.fernandocorreia.khepri.feature.coach.domain.model.Role
import com.fernandocorreia.khepri.feature.coach.ui.R as CoachR
import com.fernandocorreia.khepri.feature.coach.ui.header.CoachActivity
import com.fernandocorreia.khepri.feature.coach.ui.header.CoachHeader
import com.fernandocorreia.khepri.feature.coach.ui.header.HeaderLeading
import kotlinx.coroutines.delay

/** What the file picker offers: the server's documents (`media.allowedFileTypes`) and images, as iOS. */
private val DOCUMENT_TYPES =
    arrayOf(
        "application/pdf",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "application/vnd.ms-excel",
        "text/csv",
        "text/comma-separated-values",
        "text/tab-separated-values",
        "text/plain",
        "text/markdown",
        "application/json",
        "image/*",
    )

/**
 * One conversation, full screen as iOS (no tab bar): the messages and the reply as it streams, exercise cards, the
 * approval card, and the composer, under the coach's header. The header's "is done" lasts [CoachActivity.DONE_FLASH_MS]
 * and lives here; the entry's own start and stop tell the thread it is on screen.
 */
@Composable
fun ThreadScreen(
    viewModel: ThreadViewModel,
    onBack: () -> Unit,
    onNew: (reflection: Boolean) -> Unit,
    onExercise: (slug: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var done by remember { mutableStateOf(false) }
    var composing by remember { mutableStateOf(false) }
    var newMenu by rememberSaveable { mutableStateOf(false) }
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            ThreadEffect.ReplyDone -> done = true
        }
    }
    LaunchedEffect(done) {
        if (done) {
            delay(CoachActivity.DONE_FLASH_MS)
            done = false
        }
    }
    LifecycleStartEffect(viewModel) {
        viewModel.onEvent(ThreadEvent.Foreground)
        onStopOrDispose { viewModel.onEvent(ThreadEvent.Background) }
    }
    var attaching by rememberSaveable { mutableStateOf(false) }
    val photos =
        rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
            uri?.let { viewModel.onEvent(ThreadEvent.Attach(it.toString(), photo = true)) }
        }
    val files =
        rememberLauncherForActivityResult(OpenDocument()) { uri ->
            uri?.let { viewModel.onEvent(ThreadEvent.Attach(it.toString(), photo = false)) }
        }
    ThreadContent(
        state = state,
        chrome = ThreadChrome(done = done, composing = composing, newMenu = newMenu),
        onChrome = {
            composing = it.composing
            newMenu = it.newMenu
        },
        onEvent = viewModel::onEvent,
        onBack = onBack,
        onNew = onNew,
        onExercise = onExercise,
        onAttach = { attaching = true },
        modifier = modifier,
    )
    if (attaching) {
        AttachSheet(
            onPick = { source ->
                attaching = false
                when (source) {
                    AttachSource.Photos -> photos.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                    AttachSource.Files -> files.launch(DOCUMENT_TYPES)
                }
            },
            onDismiss = { attaching = false },
        )
    }
}

/**
 * What the screen holds beside the thread: the header's "is done" flash, the composer's focus (the header then listens,
 * as iOS), and whether the New chat menu is open.
 */
@Immutable
data class ThreadChrome(val done: Boolean = false, val composing: Boolean = false, val newMenu: Boolean = false)

/** The thread as [state] and [chrome] say; its only state of its own is layout (the header's height, the scroll). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadContent(
    state: ThreadUiState,
    chrome: ThreadChrome,
    onChrome: (ThreadChrome) -> Unit,
    onEvent: (ThreadEvent) -> Unit,
    onBack: () -> Unit,
    onNew: (reflection: Boolean) -> Unit,
    onExercise: (slug: String) -> Unit,
    onAttach: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    var headerHeight by remember { mutableIntStateOf(0) }
    val pull = rememberPullToRefreshState()
    Surface(modifier = modifier.fillMaxSize(), color = KhepriTheme.colors.background) {
        Column(Modifier.fillMaxSize().imePadding()) {
            Box(Modifier.weight(1f)) {
                PullToRefreshBox(
                    isRefreshing = state.refreshing,
                    onRefresh = { onEvent(ThreadEvent.Refresh) },
                    modifier = Modifier.fillMaxSize(),
                    state = pull,
                    // Under the header, which is drawn over the top of the list.
                    indicator = {
                        PullToRefreshDefaults.Indicator(
                            state = pull,
                            isRefreshing = state.refreshing,
                            modifier =
                                Modifier.align(Alignment.TopCenter)
                                    .padding(top = with(density) { headerHeight.toDp() }),
                        )
                    },
                ) {
                    Messages(
                        state,
                        onEvent,
                        onExercise,
                        PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = with(density) { headerHeight.toDp() } + 16.dp,
                            bottom = 16.dp,
                        ),
                    )
                }
                Overlay(state, onEvent, Modifier.padding(top = with(density) { headerHeight.toDp() }))
                CoachHeader(
                    activity = CoachActivity.resolve(state, chrome.done, listening = chrome.composing),
                    leading = HeaderLeading.Back,
                    onLeading = onBack,
                    onNew = onNew,
                    newMenu = chrome.newMenu,
                    onNewMenu = { onChrome(chrome.copy(newMenu = it)) },
                    newTag = "thread-new-conversation",
                    modifier = Modifier.statusBarsPadding().onSizeChanged { headerHeight = it.height },
                )
            }
            state.stale?.let { StalenessLine(it) }
            if (state.ended) {
                Text(
                    stringResource(R.string.this_reflection_has_ended),
                    style = MaterialTheme.typography.bodySmall,
                    color = KhepriTheme.colors.mutedForeground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp).testTag("thread-ended"),
                )
            } else {
                ThreadComposer(
                    state,
                    onEvent,
                    onAttach,
                    onFocus = { onChrome(chrome.copy(composing = it)) },
                    modifier = Modifier.navigationBarsPadding(),
                )
            }
        }
    }
}

/**
 * The messages, newest at the bottom. The list is reversed, so it stays pinned to the newest row as a reply grows or
 * text reflows (iOS `defaultScrollAnchor(.bottom)`); a new row or the coach asking for an OK brings it back there.
 */
@Composable
private fun Messages(
    state: ThreadUiState,
    onEvent: (ThreadEvent) -> Unit,
    onExercise: (String) -> Unit,
    padding: PaddingValues,
) {
    val list = rememberLazyListState()
    val reduceMotion = LocalReduceMotion.current
    // A row added under the newest message (an error, the gentle note, "Still thinking") is brought into view too.
    LaunchedEffect(
        state.messages.lastOrNull()?.id,
        state.pendingApproval,
        state.replyError,
        state.replyNote,
        state.awaitingReply,
    ) {
        if (reduceMotion || state.pendingApproval == null) list.scrollToItem(0) else list.animateScrollToItem(0)
    }
    LazyColumn(
        state = list,
        reverseLayout = true,
        contentPadding = padding,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.Bottom),
        modifier = Modifier.fillMaxSize().testTag("thread-messages"),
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
                    onDecide = { onEvent(ThreadEvent.Decide(it)) },
                )
            }
        }
        items(state.messages.asReversed(), key = { it.id }) { message ->
            MessageRow(
                message,
                state.exercises,
                onExercise = onExercise,
                onRate = { helpful -> onEvent(ThreadEvent.Rate(message.id, helpful)) },
            )
        }
    }
}

/** "Offline, showing 23:10": the page on screen is what was stored, and the last load failed. */
@Composable
private fun StalenessLine(stale: ThreadStaleness) {
    val time =
        stalenessTime(
            stale.fetchedAt,
            stale.today,
            stale.zone,
            appLocale(),
            DateFormat.is24HourFormat(LocalContext.current),
        )
    Text(
        stringResource(if (stale.offline) R.string.offline_showing_x else R.string.not_updated_showing_x, time),
        style = MaterialTheme.typography.bodySmall,
        color = KhepriTheme.colors.mutedForeground,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).testTag("thread-staleness"),
    )
}

@Composable
private fun ReplyError(problem: ReplyProblem) {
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

/** A spinner while nothing is shown yet, the failure, or what to ask in an empty thread. */
@Composable
private fun Overlay(state: ThreadUiState, onEvent: (ThreadEvent) -> Unit, modifier: Modifier = Modifier) {
    val phase = state.phase
    when {
        phase == ThreadPhase.Loading && state.messages.isEmpty() ->
            Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(Modifier.testTag("thread-loading"), color = KhepriTheme.colors.signal)
            }
        phase is ThreadPhase.Failed && phase.error != AppError.SignedOut ->
            ErrorState(
                phase.error,
                onRetry = { onEvent(ThreadEvent.Refresh) },
                modifier = modifier,
                title = stringResource(R.string.could_not_open_this_conversation),
            )
        phase == ThreadPhase.Ready && state.messages.isEmpty() -> EmptyThread(modifier)
    }
}

@Composable
private fun EmptyThread(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painterResource(CoachR.drawable.ic_bubble),
            contentDescription = null,
            tint = KhepriTheme.colors.mutedForeground,
            modifier = Modifier.size(40.dp),
        )
        Text(
            stringResource(R.string.ask_anything),
            style = MaterialTheme.typography.titleMedium,
            color = KhepriTheme.colors.foreground,
        )
        Text(
            stringResource(R.string.try_how_do_i_do_a_push_up),
            style = MaterialTheme.typography.bodyMedium,
            color = KhepriTheme.colors.mutedForeground,
            textAlign = TextAlign.Center,
        )
    }
}

@Preview
@Composable
private fun ThreadContentPreview() {
    KhepriTheme {
        ThreadContent(
            state =
                ThreadUiState(
                    phase = ThreadPhase.Ready,
                    messages =
                        listOf(
                            DisplayMessage("u1", Role.User, "How do I do a push-up?"),
                            DisplayMessage(
                                "c1",
                                Role.Coach,
                                "Hands under your **shoulders**.",
                                exercises = listOf("push-up"),
                            ),
                        ),
                ),
            chrome = ThreadChrome(),
            onChrome = {},
            onEvent = {},
            onBack = {},
            onNew = {},
            onExercise = {},
            onAttach = {},
        )
    }
}
