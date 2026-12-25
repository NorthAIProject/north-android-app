package com.fernandocorreia.khepri.feature.today.ui.nudges

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ActionRow
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.RowAction
import com.fernandocorreia.khepri.core.ui.StalenessLine
import com.fernandocorreia.khepri.core.ui.Unread
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.relativeTime
import com.fernandocorreia.khepri.feature.today.domain.model.Nudge
import com.fernandocorreia.khepri.feature.today.domain.model.Nudges
import com.fernandocorreia.khepri.feature.today.ui.components.DoneHeader
import java.time.Instant

@Composable
fun NudgesScreen(viewModel: NudgesViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    NudgesContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun NudgesContent(state: NudgesUiState, onEvent: (NudgesEvent) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().testTag("nudges")) {
        DoneHeader(stringResource(R.string.notifications), { onEvent(NudgesEvent.Done) }, "nudges-done")
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(KhepriTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
        ) {
            state.error?.let { ErrorLine(it, "nudges-error") }
            when (val list = state.page.content) {
                Loadable.Loading -> Unread(null, "nudges", onRetry = {})
                is Loadable.Failed -> Unread(list.error, "nudges", onRetry = { onEvent(NudgesEvent.Retry) })
                is Loadable.Content -> {
                    state.page.stale?.let { StalenessLine(it) }
                    Rows(list.value.items, state, onEvent)
                }
            }
        }
    }
}

@Composable
private fun Rows(nudges: List<Nudge>, state: NudgesUiState, onEvent: (NudgesEvent) -> Unit) {
    if (nudges.isEmpty()) {
        Text(
            stringResource(R.string.nothing_needs_you_right_now),
            style = MaterialTheme.typography.bodyLarge,
            color = KhepriTheme.colors.mutedForeground,
            modifier = Modifier.padding(horizontal = KhepriTheme.spacing.lg).testTag("nudges-empty"),
        )
        return
    }
    GroupedSection {
        nudges.forEach { nudge ->
            key(nudge.id) { NudgeRow(nudge, state.now, enabled = nudge.id !in state.changing, onEvent) }
        }
    }
}

@Composable
private fun NudgeRow(nudge: Nudge, now: Instant, enabled: Boolean, onEvent: (NudgesEvent) -> Unit) {
    val markRead =
        RowAction(stringResource(R.string.mark_read), R.drawable.ic_check, "nudge-read") {
                onEvent(NudgesEvent.MarkRead(nudge.id))
            }
            .takeIf { nudge.unread }
    val dismiss =
        RowAction(stringResource(R.string.dismiss), R.drawable.ic_delete, "nudge-dismiss", destructive = true) {
            onEvent(NudgesEvent.Dismiss(nudge.id))
        }
    ActionRow(
        nudge.title,
        listOfNotNull(markRead, dismiss),
        "nudge-${nudge.id}",
        enabled = enabled,
        onClick = { onEvent(NudgesEvent.Open(nudge.id)) },
        onSwipeToEnd = markRead,
    ) {
        Note(nudge, now)
    }
}

@Composable
private fun RowScope.Note(nudge: Nudge, now: Instant) {
    val dot = if (nudge.unread) KhepriTheme.colors.signal else Color.Transparent
    val unread = stringResource(R.string.unread)
    Box(
        Modifier.align(Alignment.Top).padding(top = 8.dp).size(8.dp).background(dot, CircleShape).semantics {
            // The row takes it up, so TalkBack says what the dot shows.
            if (nudge.unread) stateDescription = unread
        }
    )
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
        Text(nudge.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(nudge.body, style = MaterialTheme.typography.bodyMedium, color = KhepriTheme.colors.mutedForeground)
        Text(
            relativeTime(nudge.at, now, appLocale()),
            style = MaterialTheme.typography.bodySmall,
            color = KhepriTheme.colors.mutedForeground,
        )
    }
}

@Preview
@Composable
private fun NudgesPreview() {
    KhepriTheme {
        NudgesContent(NudgesUiState(previewNow, PageState(Loadable.Content(previewNudges))), onEvent = {})
    }
}

internal val previewNow: Instant = Instant.parse("2026-11-26T09:30:00Z")

internal val previewNudges =
    Nudges(
        listOf(
            Nudge(
                "n1",
                "No check-in for three days",
                "Thirty seconds keeps the thread.",
                "/app/check-ins",
                unread = true,
                previewNow.minusSeconds(7_200),
            ),
            Nudge(
                "n2",
                "Your week is ready",
                "Four sessions, and your sleep is steadier than last week. Have a look before you plan the next one.",
                "/app/reports",
                unread = false,
                previewNow.minusSeconds(200_000),
            ),
        ),
        unread = 1,
    )
