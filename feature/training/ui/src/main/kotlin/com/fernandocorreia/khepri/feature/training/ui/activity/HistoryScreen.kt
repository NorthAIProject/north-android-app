package com.fernandocorreia.khepri.feature.training.ui.activity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.abbreviatedDate
import com.fernandocorreia.khepri.core.ui.durationText
import com.fernandocorreia.khepri.core.ui.timeOfDay
import com.fernandocorreia.khepri.feature.training.domain.model.ActivityHistory
import com.fernandocorreia.khepri.feature.training.domain.model.ActivitySession
import com.fernandocorreia.khepri.feature.training.ui.components.PageState
import com.fernandocorreia.khepri.feature.training.ui.components.SectionPage
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.roundToInt

@Composable
fun HistoryScreen(viewModel: HistoryViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HistoryContent(state, viewModel.zone, viewModel::onEvent, modifier)
}

@Composable
internal fun HistoryContent(
    state: PageState<ActivityHistory>,
    zone: ZoneId,
    onEvent: (HistoryEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    SectionPage(
        stringResource(R.string.activity_history),
        state,
        onBack = { onEvent(HistoryEvent.Back) },
        onRefresh = { onEvent(HistoryEvent.Refresh) },
        tag = "history",
        modifier = modifier,
        actions = {
            IconButton(
                onClick = { onEvent(HistoryEvent.Log) },
                // What there is to log comes with the history.
                enabled = state.content is Loadable.Content,
                modifier = Modifier.testTag("log-activity"),
            ) {
                Icon(painterResource(R.drawable.ic_add), stringResource(R.string.log_activity))
            }
        },
    ) { history ->
        if (history.recent.isEmpty()) {
            NoActivity { onEvent(HistoryEvent.Log) }
        } else {
            GroupedSection(header = stringResource(R.string.recent)) {
                history.recent.forEach { SessionRow(it, zone) }
            }
        }
    }
}

@Composable
private fun SessionRow(session: ActivitySession, zone: ZoneId) {
    val quiet = KhepriTheme.colors.mutedForeground
    GroupedRow(Modifier.testTag("session-${session.id}")) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(session.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                listOf(abbreviatedDate(session.startedAt, zone), timeOfDay(session.startedAt, zone)).joinToString(", "),
                style = MaterialTheme.typography.bodySmall,
                color = quiet,
            )
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(durationText(session.minutes), style = MaterialTheme.typography.bodyMedium)
            session.calories?.let {
                Text(
                    stringResource(R.string.x_kcal, it.roundToInt()),
                    style = MaterialTheme.typography.bodySmall,
                    color = quiet,
                )
            }
        }
    }
}

@Composable
private fun NoActivity(onLog: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(KhepriTheme.spacing.xxl).testTag("history-empty"),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painterResource(R.drawable.ic_fitness),
            contentDescription = null,
            tint = KhepriTheme.colors.mutedForeground,
            modifier = Modifier.size(48.dp),
        )
        Text(
            stringResource(R.string.no_activity_yet),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.workouts_you_time_and_anything_you_log),
            style = MaterialTheme.typography.bodyMedium,
            color = KhepriTheme.colors.mutedForeground,
            textAlign = TextAlign.Center,
        )
        ProminentButton(
            stringResource(R.string.log_activity),
            onClick = onLog,
            modifier = Modifier.testTag("log-first-activity"),
        )
    }
}

@Preview
@Composable
private fun HistoryPreview() {
    val run = ActivitySession("1", "Running", Instant.parse("2026-10-14T07:00:00Z"), minutes = 32, calories = 310.0)
    KhepriTheme {
        HistoryContent(
            PageState(Loadable.Content(ActivityHistory(listOf(run), emptyList()))),
            ZoneOffset.UTC,
            onEvent = {},
        )
    }
}

@Preview
@Composable
private fun NoActivityPreview() {
    KhepriTheme {
        HistoryContent(
            PageState(Loadable.Content(ActivityHistory(emptyList(), emptyList()))),
            ZoneOffset.UTC,
            onEvent = {},
        )
    }
}
