package com.fernandocorreia.khepri.feature.coach.ui.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.ScreenAsk
import com.fernandocorreia.khepri.core.navigation.ui.ConsumeAsks
import com.fernandocorreia.khepri.core.ui.CollectEffects
import com.fernandocorreia.khepri.core.ui.ErrorState
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.LocalReduceMotion
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationKind
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationSummary
import com.fernandocorreia.khepri.feature.coach.ui.components.CoachUnavailableDialog
import com.fernandocorreia.khepri.feature.coach.ui.components.StalenessLine
import com.fernandocorreia.khepri.feature.coach.ui.header.CoachActivity
import com.fernandocorreia.khepri.feature.coach.ui.header.CoachHeader
import com.fernandocorreia.khepri.feature.coach.ui.header.HeaderLeading
import java.time.Instant
import kotlinx.coroutines.launch

/**
 * The Coach tab (iOS `CoachScreen`): conversations, newest first, and a way to start one. A conversation started here
 * opens through [onOpen] once this screen shows, so one that was slow to start never pulls a person off another tab.
 */
@Composable
fun CoachScreen(
    viewModel: CoachViewModel,
    onOpen: (id: String, draft: String?) -> Unit,
    onReviewSharing: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var newMenu by rememberSaveable { mutableStateOf(false) }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val reduceMotion = LocalReduceMotion.current
    val toTop: () -> Unit = { scope.launch { if (reduceMotion) list.scrollToItem(0) else list.animateScrollToItem(0) } }
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is CoachEffect.Open -> onOpen(effect.id, effect.draft)
        }
    }
    // The tab tapped again: back to the top, as Android tabs do, and reloaded.
    ConsumeAsks(pick = { (it as? ScreenAsk.ReloadRoot)?.takeIf { ask -> ask.tab == AppTab.Coach } }) {
        viewModel.onEvent(CoachEvent.Reload)
        toTop()
    }
    ConsumeAsks(pick = { it as? ScreenAsk.CoachDraft }) { viewModel.onEvent(CoachEvent.Ask(it.draft)) }
    LifecycleStartEffect(viewModel) {
        viewModel.onEvent(CoachEvent.Reload)
        onStopOrDispose {}
    }
    CoachContent(
        state = state,
        newMenu = newMenu,
        onNewMenu = { newMenu = it },
        onEvent = viewModel::onEvent,
        onOpen = { onOpen(it, null) },
        onReviewSharing = onReviewSharing,
        onTop = toTop,
        modifier = modifier,
        list = list,
    )
}

@Composable
fun CoachContent(
    state: CoachUiState,
    newMenu: Boolean,
    onNewMenu: (open: Boolean) -> Unit,
    onEvent: (CoachEvent) -> Unit,
    onOpen: (id: String) -> Unit,
    onReviewSharing: () -> Unit,
    onTop: () -> Unit,
    modifier: Modifier = Modifier,
    list: LazyListState = rememberLazyListState(),
) {
    val density = LocalDensity.current
    var headerHeight by remember { mutableIntStateOf(0) }
    val top = with(density) { headerHeight.toDp() }
    val conversations = state.conversations
    Surface(modifier = modifier.fillMaxSize().testTag("coach-screen"), color = KhepriTheme.colors.background) {
        Box {
            when {
                state.aiOff -> AiOffView(onReviewSharing, Modifier.padding(top = top))
                conversations is Loadable.Failed ->
                    ErrorState(
                        conversations.error,
                        onRetry = { onEvent(CoachEvent.Refresh) },
                        modifier = Modifier.padding(top = top),
                        title = stringResource(R.string.coach_unavailable),
                    )
                conversations is Loadable.Content -> Conversations(conversations, state, onEvent, onOpen, list, top)
                else ->
                    Box(Modifier.fillMaxSize().padding(top = top), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.testTag("coach-loading"), color = KhepriTheme.colors.signal)
                    }
            }
            CoachHeader(
                activity =
                    if (!state.aiOff && conversations == Loadable.Loading) CoachActivity.CatchingUp
                    else CoachActivity.Ready,
                leading = HeaderLeading.Conversations,
                onLeading = onTop,
                // Nothing the coach could answer while AI is off.
                onNew = if (state.aiOff) null else { reflection -> onEvent(CoachEvent.New(reflection)) },
                newMenu = newMenu,
                onNewMenu = onNewMenu,
                anchorsTour = true,
                modifier = Modifier.statusBarsPadding().onSizeChanged { headerHeight = it.height },
            )
        }
    }
    state.problem?.let { CoachUnavailableDialog(it, onDismiss = { onEvent(CoachEvent.DismissProblem) }) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Conversations(
    content: Loadable.Content<List<ConversationSummary>>,
    state: CoachUiState,
    onEvent: (CoachEvent) -> Unit,
    onOpen: (String) -> Unit,
    list: LazyListState,
    top: Dp,
    modifier: Modifier = Modifier,
) {
    val pull = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = content.refreshing,
        onRefresh = { onEvent(CoachEvent.Refresh) },
        modifier = modifier.fillMaxSize(),
        state = pull,
        // Under the header, which is drawn over the top of the list.
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = pull,
                isRefreshing = content.refreshing,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = top),
            )
        },
    ) {
        if (content.value.isEmpty()) {
            EmptyCoach(onStart = { onEvent(CoachEvent.New(reflection = false)) }, Modifier.padding(top = top))
        } else {
            LazyColumn(
                state = list,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top + 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize().testTag("conversation-list"),
            ) {
                state.stale?.let { item(key = "stale") { StalenessLine(it, Modifier.testTag("coach-staleness")) } }
                items(content.value, key = { it.id }) { conversation ->
                    ConversationRow(
                        conversation,
                        state.now,
                        onOpen = { onOpen(conversation.id) },
                        onDelete = { onEvent(CoachEvent.Delete(conversation.id)) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
}

/** No icon, as iOS: the header's mark already says who is listening. */
@Composable
private fun EmptyCoach(onStart: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.talk_to_your_coach),
            style = MaterialTheme.typography.titleLarge,
            color = KhepriTheme.colors.foreground,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.ask_about_training_a_goal_or_how_your),
            style = MaterialTheme.typography.bodyMedium,
            color = KhepriTheme.colors.mutedForeground,
            textAlign = TextAlign.Center,
        )
        ProminentButton(
            stringResource(R.string.start_a_conversation),
            onClick = onStart,
            modifier = Modifier.padding(top = 8.dp).testTag("start-conversation"),
        )
    }
}

@Preview
@Composable
private fun CoachContentPreview() {
    val now = Instant.parse("2026-12-13T10:00:00Z")
    KhepriTheme {
        CoachContent(
            CoachUiState(
                conversations =
                    Loadable.Content(
                        listOf(ConversationSummary("c1", "Push-up form", ConversationKind.Chat, ended = false, now))
                    ),
                now = now,
            ),
            newMenu = false,
            onNewMenu = {},
            onEvent = {},
            onOpen = {},
            onReviewSharing = {},
            onTop = {},
        )
    }
}
