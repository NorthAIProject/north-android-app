package com.fernandocorreia.khepri.feature.coach.ui.memories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.ErrorState
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionTopBar
import com.fernandocorreia.khepri.core.ui.description
import com.fernandocorreia.khepri.feature.coach.domain.model.Memory
import com.fernandocorreia.khepri.feature.coach.domain.model.MemoryList
import com.fernandocorreia.khepri.feature.coach.domain.model.MemoryUse
import com.fernandocorreia.khepri.feature.coach.ui.R as CoachR

/** iOS `MemoriesScreen`, the More section `memories`: what the coach proposed to remember, and what it keeps. */
@Composable
fun MemoriesScreen(viewModel: MemoriesViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleStartEffect(viewModel) {
        onStopOrDispose { viewModel.state.value.undoable?.let { viewModel.onEvent(MemoriesEvent.CommitForget(it)) } }
    }
    MemoriesContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun MemoriesContent(state: MemoriesUiState, onEvent: (MemoriesEvent) -> Unit, modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier.testTag("memories-screen"),
        containerColor = KhepriTheme.colors.background,
        topBar = {
            SectionTopBar(stringResource(R.string.memories), onBack = { onEvent(MemoriesEvent.Back) }) {
                IconButton(onClick = { onEvent(MemoriesEvent.Add) }, modifier = Modifier.testTag("memories-add")) {
                    Icon(painterResource(CoachR.drawable.ic_add), stringResource(R.string.add_memory))
                }
            }
        },
        snackbarHost = { UndoForget(state.undoable, onEvent) },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (val memories = state.memories) {
                Loadable.Loading ->
                    CircularProgressIndicator(
                        Modifier.align(Alignment.Center).testTag("memories-loading"),
                        color = KhepriTheme.colors.signal,
                    )
                is Loadable.Failed ->
                    ErrorState(
                        memories.error,
                        onRetry = { onEvent(MemoriesEvent.Reload) },
                        title = stringResource(R.string.memories_did_not_load),
                    )
                is Loadable.Content -> Memories(memories, state, onEvent)
            }
        }
    }
    val categories = state.categories(state.editor?.category)
    MemoryEditorSheet(state.editor, categories, onEvent)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Memories(content: Loadable.Content<MemoryList>, state: MemoriesUiState, onEvent: (MemoriesEvent) -> Unit) {
    PullToRefreshBox(isRefreshing = content.refreshing, onRefresh = { onEvent(MemoriesEvent.Refresh) }) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("memories-list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            state.problem?.let { item(key = "problem") { Problem(it) } }
            pending(content.value.pending, state, onEvent)
            remembered(state.remembered(content.value), state, onEvent)
        }
    }
}

private fun LazyListScope.pending(pending: List<Memory>, state: MemoriesUiState, onEvent: (MemoriesEvent) -> Unit) {
    if (pending.isEmpty()) return
    item(key = "pending-header") { Header(R.string.waiting_for_you) }
    items(pending, key = { "pending-" + it.id }) { memory ->
        Card {
            PendingMemory(
                memory,
                busy = memory.id in state.busy,
                onKeep = { onEvent(MemoriesEvent.Keep(memory.id)) },
                onDiscard = { onEvent(MemoriesEvent.Discard(memory.id)) },
            )
        }
    }
    item(key = "pending-footer") { Footer(R.string.things_your_coach_noticed_in) }
}

private fun LazyListScope.remembered(
    remembered: List<Memory>,
    state: MemoriesUiState,
    onEvent: (MemoriesEvent) -> Unit,
) {
    item(key = "remembered-header") { Header(R.string.remembered) }
    if (remembered.isEmpty()) {
        item(key = "remembered-empty") {
            Text(
                stringResource(R.string.nothing_yet_add_something_your_coach),
                style = MaterialTheme.typography.bodyMedium,
                color = KhepriTheme.colors.mutedForeground,
                modifier = Modifier.padding(horizontal = 4.dp).testTag("memories-empty"),
            )
        }
        return
    }
    items(remembered, key = { it.id }) { memory ->
        RememberedMemory(
            memory,
            busy = memory.id in state.busy,
            onUse = { onEvent(MemoriesEvent.Use(memory.id, it)) },
            onEdit = { onEvent(MemoriesEvent.Edit(memory)) },
            onForget = { onEvent(MemoriesEvent.Forget(memory.id)) },
            modifier = Modifier.animateItem(),
        )
    }
    item(key = "remembered-footer") { Footer(R.string.touch_and_hold_to_choose_when_your_coach) }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Surface(
        color = KhepriTheme.colors.surface,
        shape = RoundedCornerShape(KhepriTheme.radii.medium),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(KhepriTheme.radii.medium)),
        content = content,
    )
}

@Composable
private fun Header(text: Int) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.titleSmall,
        color = KhepriTheme.colors.mutedForeground,
        modifier = Modifier.padding(start = 4.dp, top = 12.dp).semantics { heading() },
    )
}

@Composable
private fun Footer(text: Int) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.bodySmall,
        color = KhepriTheme.colors.mutedForeground,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun Problem(error: AppError) {
    Text(
        error.description(),
        style = MaterialTheme.typography.bodyMedium,
        color = KhepriTheme.colors.destructive,
        modifier =
            Modifier.padding(horizontal = 4.dp)
                .semantics { liveRegion = LiveRegionMode.Polite }
                .testTag("memories-problem"),
    )
}

/** "Memory forgotten" with Undo, for a while; when it goes by itself the server hears of it. */
@Composable
private fun UndoForget(undoable: String?, onEvent: (MemoriesEvent) -> Unit) {
    val snackbars = remember { SnackbarHostState() }
    val forgotten = stringResource(R.string.memory_forgotten)
    val undo = stringResource(R.string.undo)
    val latestOnEvent by rememberUpdatedState(onEvent)
    LaunchedEffect(undoable) {
        if (undoable != null) {
            val result = snackbars.showSnackbar(forgotten, actionLabel = undo, duration = SnackbarDuration.Long)
            latestOnEvent(
                if (result == SnackbarResult.ActionPerformed) MemoriesEvent.UndoForget(undoable)
                else MemoriesEvent.CommitForget(undoable)
            )
        }
    }
    SnackbarHost(snackbars) { Snackbar(it, Modifier.testTag("memories-undo")) }
}

@Preview
@Composable
private fun MemoriesContentPreview() {
    KhepriTheme {
        MemoriesContent(
            MemoriesUiState(
                memories =
                    Loadable.Content(
                        MemoryList(
                            pending =
                                listOf(
                                    Memory("p1", "schedule", "Trains before work, around 6:30", MemoryUse.WhenRelevant)
                                ),
                            remembered = listOf(Memory("m1", "injury", "Left knee: no deep squats", MemoryUse.Always)),
                            categories = listOf("general", "injury", "schedule"),
                        )
                    )
            ),
            onEvent = {},
        )
    }
}
