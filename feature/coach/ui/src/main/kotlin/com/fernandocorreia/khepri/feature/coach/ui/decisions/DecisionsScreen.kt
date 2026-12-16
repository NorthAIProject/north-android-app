package com.fernandocorreia.khepri.feature.coach.ui.decisions

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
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
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.fernandocorreia.khepri.core.ui.abbreviatedDate
import com.fernandocorreia.khepri.core.ui.description
import com.fernandocorreia.khepri.feature.coach.domain.model.Decision
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionCalibration
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionHeld
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionLog
import com.fernandocorreia.khepri.feature.coach.ui.R as CoachR
import com.fernandocorreia.khepri.feature.coach.ui.list.DeleteBackground
import java.time.Instant
import java.time.ZoneId

/**
 * iOS `DecisionsScreen`, the More section `decisions`: what was chosen and why, and later how it turned out. The coach
 * reads it when a similar choice comes up.
 */
@Composable
fun DecisionsScreen(viewModel: DecisionsViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleStartEffect(viewModel) {
        onStopOrDispose { viewModel.state.value.undoable?.let { viewModel.onEvent(DecisionsEvent.CommitDelete(it)) } }
    }
    DecisionsContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun DecisionsContent(
    state: DecisionsUiState,
    onEvent: (DecisionsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.testTag("decisions-screen"),
        containerColor = KhepriTheme.colors.background,
        topBar = {
            SectionTopBar(stringResource(R.string.decisions), onBack = { onEvent(DecisionsEvent.Back) }) {
                IconButton(onClick = { onEvent(DecisionsEvent.New) }, modifier = Modifier.testTag("decisions-add")) {
                    Icon(painterResource(CoachR.drawable.ic_add), stringResource(R.string.new_decision))
                }
            }
        },
        snackbarHost = { UndoDelete(state.undoable, onEvent) },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (val log = state.log) {
                Loadable.Loading ->
                    CircularProgressIndicator(
                        Modifier.align(Alignment.Center).testTag("decisions-loading"),
                        color = KhepriTheme.colors.signal,
                    )
                is Loadable.Failed ->
                    ErrorState(
                        log.error,
                        onRetry = { onEvent(DecisionsEvent.Reload) },
                        title = stringResource(R.string.decisions_did_not_load),
                    )
                is Loadable.Content -> Log(log, state, onEvent)
            }
        }
    }
    NewDecisionSheet(state.creating, onEvent)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Log(content: Loadable.Content<DecisionLog>, state: DecisionsUiState, onEvent: (DecisionsEvent) -> Unit) {
    val decisions = state.shown(content.value)
    PullToRefreshBox(isRefreshing = content.refreshing, onRefresh = { onEvent(DecisionsEvent.Refresh) }) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("decisions-list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            state.problem?.let { item(key = "problem") { Problem(it) } }
            content.value.calibration
                ?.takeIf { it.revisited > 0 }
                ?.let { item(key = "calibration") { Calibration(it) } }
            if (decisions.isEmpty()) {
                item(key = "empty") {
                    Text(
                        stringResource(R.string.write_down_a_decision_as_you_make_it),
                        style = MaterialTheme.typography.bodyMedium,
                        color = KhepriTheme.colors.mutedForeground,
                        modifier = Modifier.padding(horizontal = 4.dp).testTag("decisions-empty"),
                    )
                }
            }
            items(decisions, key = { it.id }) { decision ->
                DecisionRow(
                    decision,
                    state.zone,
                    onOpen = { onEvent(DecisionsEvent.Open(decision.id)) },
                    onDelete = { onEvent(DecisionsEvent.Delete(decision.id)) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}

/** "7 looked back on: 4 held, 2 partly, 1 didn't". */
@Composable
private fun Calibration(calibration: DecisionCalibration) {
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(KhepriTheme.radii.medium))
            .background(KhepriTheme.colors.surface)
            .padding(16.dp)
            .semantics(mergeDescendants = true) {}
            .testTag("decisions-calibration"),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(CoachR.drawable.ic_scope),
            contentDescription = null,
            tint = KhepriTheme.colors.signal,
            modifier = Modifier.size(20.dp),
        )
        Text(
            stringResource(
                R.string.x_looked_back_on_x_held_x_partly_x_didnt,
                calibration.revisited,
                calibration.yes,
                calibration.partly,
                calibration.no,
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** Tap to open it; a swipe towards the start deletes it, as iOS's swipe action, and TalkBack offers Delete too. */
@Composable
private fun DecisionRow(
    decision: Decision,
    zone: ZoneId,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Not saved: a row that comes back would come back swiped away.
    val swipe = remember { SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled) { width -> width / 2 } }
    val delete = stringResource(R.string.delete)
    SwipeToDismissBox(
        state = swipe,
        backgroundContent = { DeleteBackground() },
        modifier = modifier.clip(RoundedCornerShape(KhepriTheme.radii.medium)),
        enableDismissFromStartToEnd = false,
        onDismiss = { if (it == SwipeToDismissBoxValue.EndToStart) onDelete() },
    ) {
        Column(
            Modifier.fillMaxWidth()
                .background(KhepriTheme.colors.surface)
                .clickable(onClick = onOpen)
                .semantics(mergeDescendants = true) {
                    customActions = listOf(CustomAccessibilityAction(delete) { onDelete().let { true } })
                }
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag("decision-row"),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(decision.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            val open = decision.outcome.isBlank()
            Text(
                if (open) stringResource(R.string.how_did_it_turn_out_tap_to_add) else decision.outcome,
                style = MaterialTheme.typography.bodyMedium,
                color = if (open) KhepriTheme.colors.signal else KhepriTheme.colors.mutedForeground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                abbreviatedDate(decision.decidedAt, zone),
                style = MaterialTheme.typography.bodySmall,
                color = KhepriTheme.colors.mutedForeground,
            )
        }
    }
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
                .testTag("decisions-problem"),
    )
}

/** "Decision deleted" with Undo, for a while; when it goes by itself the server hears of it. */
@Composable
private fun UndoDelete(undoable: String?, onEvent: (DecisionsEvent) -> Unit) {
    val snackbars = remember { SnackbarHostState() }
    val deleted = stringResource(R.string.decision_deleted)
    val undo = stringResource(R.string.undo)
    val latestOnEvent by rememberUpdatedState(onEvent)
    LaunchedEffect(undoable) {
        if (undoable != null) {
            val result = snackbars.showSnackbar(deleted, actionLabel = undo, duration = SnackbarDuration.Long)
            latestOnEvent(
                if (result == SnackbarResult.ActionPerformed) DecisionsEvent.UndoDelete(undoable)
                else DecisionsEvent.CommitDelete(undoable)
            )
        }
    }
    SnackbarHost(snackbars) { Snackbar(it, Modifier.testTag("decisions-undo")) }
}

@Preview
@Composable
private fun DecisionsContentPreview() {
    KhepriTheme {
        DecisionsContent(
            DecisionsUiState(
                log =
                    Loadable.Content(
                        DecisionLog(
                            listOf(
                                Decision(
                                    "d1",
                                    "Run the half in December or March",
                                    "December or March",
                                    "The knee needs the extra weeks.",
                                    "March. The knee held up.",
                                    Instant.parse("2026-09-20T12:00:00Z"),
                                    DecisionHeld.Yes,
                                )
                            ),
                            DecisionCalibration(4, 2, 1),
                        )
                    )
            ),
            onEvent = {},
        )
    }
}
