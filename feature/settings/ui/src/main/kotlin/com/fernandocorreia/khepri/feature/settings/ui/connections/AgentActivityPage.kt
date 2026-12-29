package com.fernandocorreia.khepri.feature.settings.ui.connections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.abbreviatedDate
import com.fernandocorreia.khepri.core.ui.timeOfDay
import com.fernandocorreia.khepri.feature.settings.domain.model.AgentActivity
import com.fernandocorreia.khepri.feature.settings.domain.model.ToolOutcome
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
import com.fernandocorreia.khepri.feature.settings.ui.edit.EditablePage
import com.fernandocorreia.khepri.feature.settings.ui.edit.InfoLine
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

@Composable
internal fun AgentActivityPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AgentActivityViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AgentActivityContent(state, viewModel::onEvent, onBack, modifier)
}

/** Each call: the tool, how it ended (orange unless it ran), who made it and when. */
@Composable
internal fun AgentActivityContent(
    state: AgentActivityUiState,
    onEvent: (AgentActivityEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    EditablePage(
        title = stringResource(R.string.activity),
        editable = state.calls,
        onBack = onBack,
        onRetry = { onEvent(AgentActivityEvent.Retry) },
        tag = "activity-page",
        modifier = modifier,
    ) { calls ->
        GroupedSection {
            if (calls.isEmpty()) InfoLine(stringResource(R.string.nothing_yet), muted = true, tag = "activity-empty")
            calls.forEach { CallRow(it, state.zone) }
        }
    }
}

@Composable
private fun CallRow(call: AgentActivity, zone: ZoneId) {
    val who = stringResource(if (call.surface == AGENT_SURFACE) R.string.agent else R.string.coach)
    val outcome =
        when (call.outcome) {
            ToolOutcome.Executed -> stringResource(R.string.executed)
            ToolOutcome.Failed -> stringResource(R.string.failed)
            ToolOutcome.Declined -> stringResource(R.string.declined)
            ToolOutcome.Unknown -> null
        }
    val muted = KhepriTheme.colors.mutedForeground
    GroupedRow(Modifier.semantics(mergeDescendants = true) {}.testTag("activity-${call.id}")) {
        Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
            Row(horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
                Text(
                    call.tool.toolName(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = KhepriTheme.colors.foreground,
                    modifier = Modifier.weight(1f),
                )
                if (outcome != null) {
                    Text(
                        outcome,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (call.outcome == ToolOutcome.Executed) muted else KhepriTheme.colors.warning,
                    )
                }
            }
            Text(
                stringResource(
                    R.string.x_x_2,
                    who,
                    stringResource(
                        R.string.x_at_x,
                        abbreviatedDate(call.createdAt, zone),
                        timeOfDay(call.createdAt, zone),
                    ),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = muted,
            )
        }
    }
}

/** iOS: `log_check_in` reads "Log Check In". */
private fun String.toolName(): String =
    split('_')
        .filter { it.isNotEmpty() }
        .joinToString(" ") { word -> word.replaceFirstChar { it.titlecase(Locale.ROOT) } }

private const val AGENT_SURFACE = "mcp"

internal val previewActivity =
    listOf(
        AgentActivity("e1", "log_check_in", "mcp", ToolOutcome.Executed, Instant.parse("2026-12-20T09:00:00Z")),
        AgentActivity("e2", "update_plan", "coach", ToolOutcome.Declined, Instant.parse("2026-12-19T18:30:00Z")),
    )

@Preview
@Composable
private fun AgentActivityPreview() {
    KhepriTheme {
        AgentActivityContent(
            AgentActivityUiState(Editable(previewActivity, previewActivity), ZoneOffset.UTC),
            onEvent = {},
            onBack = {},
        )
    }
}
