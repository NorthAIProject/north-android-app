package com.fernandocorreia.khepri.feature.settings.ui.connections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.navigation.ui.HoldSheet
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.core.ui.description
import com.fernandocorreia.khepri.feature.settings.domain.model.AgentConnection
import com.fernandocorreia.khepri.feature.settings.domain.model.AgentKind
import com.fernandocorreia.khepri.feature.settings.domain.model.CreatedAgent
import com.fernandocorreia.khepri.feature.settings.ui.edit.ChoiceRow
import com.fernandocorreia.khepri.feature.settings.ui.edit.InfoLine
import com.fernandocorreia.khepri.feature.settings.ui.edit.monoStyle
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
internal fun NewAgentSheet(
    route: Sheet.NewAgent,
    modifier: Modifier = Modifier,
    viewModel: NewAgentViewModel =
        hiltViewModel<NewAgentViewModel, NewAgentViewModel.Factory>(creationCallback = { it.create(route) }),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    NewAgentContent(state, viewModel::onEvent, modifier)
}

/** Connect an Agent: a name and a kind; then the token, shown once, the agent's setup and the MCP endpoint. */
@Composable
internal fun NewAgentContent(state: NewAgentUiState, onEvent: (NewAgentEvent) -> Unit, modifier: Modifier = Modifier) {
    HoldSheet(state.held)
    Column(
        modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = KhepriTheme.spacing.lg)
            .padding(bottom = KhepriTheme.spacing.lg)
            .testTag("new-agent-sheet"),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
    ) {
        val created = state.created
        Text(
            created?.connection?.name ?: stringResource(R.string.connect_an_agent),
            style = MaterialTheme.typography.titleLarge,
            color = KhepriTheme.colors.foreground,
            // The form turning into the token is announced: nothing else says so to TalkBack.
            modifier =
                Modifier.semantics {
                    heading()
                    if (created != null) liveRegion = LiveRegionMode.Polite
                },
        )
        if (created == null) Form(state, onEvent) else Token(created, state.copied, state.copiedConfig, onEvent)
    }
}

@Composable
private fun Form(state: NewAgentUiState, onEvent: (NewAgentEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg)) {
        KhepriTextField(
            value = state.name,
            onValueChange = { onEvent(NewAgentEvent.NameTyped(it)) },
            label = stringResource(R.string.name_e_g_work_laptop),
            enabled = !state.creating,
            keyboardOptions =
                KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onEvent(NewAgentEvent.Create) }),
            modifier = Modifier.testTag("new-agent-name"),
        )
        GroupedSection(Modifier.selectableGroup(), header = stringResource(R.string.agent)) {
            offeredKinds.forEach { kind ->
                ChoiceRow(
                    label = stringResource(kind.label()),
                    selected = kind == state.kind,
                    onClick = { onEvent(NewAgentEvent.Pick(kind)) },
                    enabled = !state.creating,
                    modifier = Modifier.testTag("new-agent-kind-${kind.wire}"),
                )
            }
        }
        Problem(state.error)
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = { onEvent(NewAgentEvent.Cancel) },
                enabled = !state.creating,
                modifier = Modifier.testTag("new-agent-cancel"),
            ) {
                Text(stringResource(R.string.cancel))
            }
            val creating = stringResource(R.string.saving)
            Button(
                onClick = { onEvent(NewAgentEvent.Create) },
                enabled = state.canCreate,
                modifier =
                    Modifier.semantics { if (state.creating) stateDescription = creating }.testTag("new-agent-create"),
            ) {
                if (state.creating) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = KhepriTheme.colors.primaryForeground,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(stringResource(R.string.create), Modifier.padding(start = if (state.creating) 8.dp else 0.dp))
            }
        }
    }
}

/**
 * iOS `TokenSheet`: the only time the token is visible. Done always closes; anything else waits for Copy Token. The
 * setup snippet can embed the token, so it is copied as sensitive too. Neither can be selected: the selection toolbar's
 * own Copy would leave them unmarked, and the system would show them.
 */
@Composable
private fun Token(created: CreatedAgent, copied: Boolean, copiedConfig: Boolean, onEvent: (NewAgentEvent) -> Unit) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg)) {
        GroupedSection(
            header = stringResource(R.string.token),
            footer = stringResource(R.string.shown_once_if_you_lose_it_revoke_this),
        ) {
            InfoLine(created.token, muted = false, tag = "new-agent-token", style = monoStyle())
            CopyRow(R.string.copy_token, copied, tag = "new-agent-copy-token") {
                scope.launch {
                    clipboard.copy(created.token, sensitive = true)
                    onEvent(NewAgentEvent.Copied)
                }
            }
        }
        val config = created.config
        if (config != null) {
            val label = created.configLabel ?: stringResource(R.string.setup)
            GroupedSection(header = label.split(' ').joinToString(" ") { it.capitalized() }) {
                InfoLine(config, muted = false, tag = "new-agent-config", style = monoStyle())
                CopyRow(R.string.copy, copiedConfig, tag = "new-agent-copy-config") {
                    scope.launch {
                        clipboard.copy(config, sensitive = true)
                        onEvent(NewAgentEvent.CopiedConfig)
                    }
                }
            }
        }
        GroupedSection(header = stringResource(R.string.mcp_endpoint)) {
            InfoLine(created.endpoint, muted = false, tag = "new-agent-endpoint", selectable = true)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Button(onClick = { onEvent(NewAgentEvent.Done) }, modifier = Modifier.testTag("new-agent-done")) {
                Text(stringResource(R.string.done))
            }
        }
    }
}

@Composable
private fun Problem(error: AppError?) {
    val shown = error?.takeUnless { it is AppError.SignedOut } ?: return
    Text(
        shown.description(),
        style = MaterialTheme.typography.bodyMedium,
        color = KhepriTheme.colors.destructive,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("new-agent-error"),
    )
}

/** iOS `localizedCapitalized` on the config's label ("terminal" reads "Terminal"). */
private fun String.capitalized(): String = replaceFirstChar { it.titlecase(Locale.ROOT) }

/** The names iOS shows for each kind it offers. */
private fun AgentKind.label(): Int =
    when (this) {
        AgentKind.ClaudeCode -> R.string.claude_code
        AgentKind.Codex -> R.string.codex
        AgentKind.Hermes -> R.string.hermes
        AgentKind.Other,
        AgentKind.Unknown -> R.string.other
    }

internal val previewCreated =
    CreatedAgent(
        connection = AgentConnection("a1", "Work laptop", AgentKind.ClaudeCode, "Claude Code"),
        token = "nk_live_ab12-example-token",
        endpoint = "https://kheprios.com/mcp",
        configLabel = "terminal",
        config = "claude mcp add --transport http khepri https://kheprios.com/mcp",
    )

@Preview
@Composable
private fun NewAgentPreview() {
    KhepriTheme { NewAgentContent(NewAgentUiState(name = "Work laptop"), onEvent = {}) }
}

@Preview
@Composable
private fun NewAgentTokenPreview() {
    KhepriTheme { NewAgentContent(NewAgentUiState(created = previewCreated), onEvent = {}) }
}
