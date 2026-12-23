package com.fernandocorreia.khepri.feature.settings.ui.connections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.core.ui.openOrIgnore
import com.fernandocorreia.khepri.core.ui.relativeTime
import com.fernandocorreia.khepri.core.ui.shareText
import com.fernandocorreia.khepri.feature.settings.domain.model.AgentConnection
import com.fernandocorreia.khepri.feature.settings.domain.model.AgentConnections
import com.fernandocorreia.khepri.feature.settings.domain.model.AgentKind
import com.fernandocorreia.khepri.feature.settings.domain.model.AssistantSetup
import com.fernandocorreia.khepri.feature.settings.ui.R as SettingsR
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
import com.fernandocorreia.khepri.feature.settings.ui.edit.EditablePage
import com.fernandocorreia.khepri.feature.settings.ui.edit.InfoLine
import com.fernandocorreia.khepri.feature.settings.ui.edit.TwoLineText
import com.fernandocorreia.khepri.feature.settings.ui.edit.monoStyle
import java.time.Instant
import kotlinx.coroutines.launch

@Composable
internal fun AssistantsPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AssistantsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AssistantsContent(state, viewModel::onEvent, onBack, modifier)
}

/**
 * What an assistant can answer, the agents connected, Connect an Agent and Activity, then how to connect an assistant
 * that signs in (the connector URL) or one that takes a key (the message to send it). Copy shows Copied until the page
 * is left.
 */
@Composable
internal fun AssistantsContent(
    state: AssistantsUiState,
    onEvent: (AssistantsEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    EditablePage(
        title = stringResource(R.string.ai_assistants),
        editable = state.list,
        onBack = onBack,
        onRetry = { onEvent(AssistantsEvent.Retry) },
        tag = "assistants-page",
        modifier = modifier,
    ) { list ->
        Examples()
        Agents(list, state.now, onRevoke = { onEvent(AssistantsEvent.Revoke(it)) }, revoking = state.list.saving)
        GroupedSection {
            NavigationRow(
                stringResource(R.string.connect_an_agent),
                onClick = { onEvent(AssistantsEvent.Connect(AgentKind.ClaudeCode)) },
                icon = painterResource(SettingsR.drawable.ic_add),
                chevron = false,
                modifier = Modifier.testTag("assistants-connect"),
            )
            NavigationRow(
                stringResource(R.string.activity),
                onClick = { onEvent(AssistantsEvent.OpenActivity) },
                modifier = Modifier.testTag("assistants-activity"),
            )
        }
        ConnectSections(AssistantSetup.of(list.connectorUrl)) { onEvent(AssistantsEvent.Connect(AgentKind.Other)) }
    }
}

/**
 * What a connected assistant can answer. Each question is served by a real tool in north-client's MCP catalog: mood by
 * `list_check_ins`, goals by `search_goals`, training by `get_fitness_summary`. No assistant is named (store copy).
 */
@Composable
private fun Examples() {
    val links = LocalUriHandler.current
    GroupedSection(header = stringResource(R.string.what_can_it_do)) {
        GroupedRow(Modifier.testTag("assistants-examples")) {
            Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
                Text(
                    stringResource(R.string.once_connected_ask_it_things_like),
                    style = MaterialTheme.typography.bodyMedium,
                    color = KhepriTheme.colors.mutedForeground,
                )
                listOf(
                        R.string.how_has_my_mood_been_this_week,
                        R.string.how_am_i_doing_on_my_goals,
                        R.string.how_much_have_i_trained_lately,
                    )
                    .forEach { Text(stringResource(it), style = MaterialTheme.typography.bodyLarge) }
            }
        }
        NavigationRow(
            stringResource(R.string.learn_more),
            onClick = { links.openOrIgnore(AssistantSetup.GUIDE_URL) },
            icon = painterResource(SettingsR.drawable.ic_open_in_new),
            chevron = false,
            modifier = Modifier.testTag("assistants-learn-more"),
        )
    }
}

@Composable
private fun Agents(list: AgentConnections, now: Instant, onRevoke: (String) -> Unit, revoking: Boolean) {
    GroupedSection(footer = stringResource(R.string.agents_act_on_your_behalf_with_the_same)) {
        if (list.connections.isEmpty()) {
            InfoLine(stringResource(R.string.no_agents_connected), muted = true, tag = "assistants-empty")
        }
        list.connections.forEach { AgentRow(it, now, onRevoke = { onRevoke(it.id) }, enabled = !revoking) }
    }
}

/** iOS's swipe to Revoke: an overflow menu here, and a TalkBack action on the row. */
@Composable
private fun AgentRow(agent: AgentConnection, now: Instant, onRevoke: () -> Unit, enabled: Boolean) {
    var menu by remember { mutableStateOf(false) }
    val revoke = stringResource(R.string.revoke)
    val kind = if (agent.kind == AgentKind.Other) stringResource(R.string.other) else agent.kindLabel
    val used = agent.lastUsedAt
    val detail =
        if (used == null) {
            stringResource(R.string.x_never_used, kind)
        } else {
            stringResource(R.string.x_used_x, kind, relativeTime(used, now, appLocale()))
        }
    GroupedRow(
        Modifier.semantics(mergeDescendants = true) {
                if (enabled)
                    customActions =
                        listOf(
                            CustomAccessibilityAction(revoke) {
                                onRevoke()
                                true
                            }
                        )
            }
            .testTag("assistants-agent-${agent.id}")
    ) {
        TwoLineText(agent.name, detail, Modifier.weight(1f))
        Box {
            IconButton(
                onClick = { menu = true },
                enabled = enabled,
                modifier = Modifier.testTag("assistants-agent-menu-${agent.id}"),
            ) {
                Icon(
                    painterResource(SettingsR.drawable.ic_more),
                    contentDescription = stringResource(R.string.x_x_2, stringResource(R.string.more), agent.name),
                    tint = KhepriTheme.colors.mutedForeground,
                )
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text(revoke, color = KhepriTheme.colors.destructive) },
                    onClick = {
                        menu = false
                        onRevoke()
                    },
                    modifier = Modifier.testTag("assistants-revoke-${agent.id}"),
                )
            }
        }
    }
}

/**
 * Connecting an assistant without a config file: the connector URL for one that signs in, and a message for one that
 * builds the connector itself and asks for the key through its secure credential prompt.
 */
@Composable
private fun ConnectSections(setup: AssistantSetup, onCreateKey: () -> Unit) {
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var copiedUrl by rememberSaveable { mutableStateOf(false) }
    var copiedMessage by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xl)) {
        GroupedSection(
            header = stringResource(R.string.connect_your_ai_assistant),
            footer = stringResource(R.string.works_with_mcp_compatible_ai_assistants),
        ) {
            InfoLine(
                setup.connectorUrl,
                muted = false,
                tag = "assistants-connector-url",
                style = monoStyle(),
                selectable = true,
            )
            CopyRow(R.string.copy_url, copiedUrl, tag = "assistants-copy-url") {
                scope.launch {
                    clipboard.copy(setup.connectorUrl)
                    copiedUrl = true
                }
            }
        }
        GroupedSection(header = stringResource(R.string.claude_or_chatgpt_sign_in)) {
            listOf(
                    R.string.text_1_open_settings_connectors,
                    R.string.text_2_choose_add_custom_connector,
                    R.string.text_3_paste_the_connector_url,
                    R.string.text_4_sign_in_to_khepri_and_approve_no_key,
                )
                .forEachIndexed { index, step ->
                    InfoLine(stringResource(step), muted = false, tag = "assistants-step-$index")
                }
        }
        GroupedSection(
            header = stringResource(R.string.muse_or_an_assistant_with_a_secure),
            footer = stringResource(R.string.create_a_key_then_send_your_assistant),
        ) {
            NavigationRow(
                stringResource(R.string.create_a_key),
                onClick = onCreateKey,
                icon = painterResource(SettingsR.drawable.ic_key),
                chevron = false,
                modifier = Modifier.testTag("assistants-create-key"),
            )
            InfoLine(setup.message, muted = false, tag = "assistants-message", style = monoStyle(), selectable = true)
            CopyRow(R.string.copy_message, copiedMessage, tag = "assistants-copy-message") {
                scope.launch {
                    clipboard.copy(setup.message)
                    copiedMessage = true
                }
            }
            NavigationRow(
                stringResource(R.string.send_setup_to_my_computer),
                onClick = { context.shareText(setup.shareText) },
                icon = painterResource(SettingsR.drawable.ic_share),
                chevron = false,
                modifier = Modifier.testTag("assistants-share"),
            )
        }
    }
}

/** A Copy button that reads Copied, with a check, once tapped; TalkBack hears the change. */
@Composable
internal fun CopyRow(label: Int, copied: Boolean, tag: String, onCopy: () -> Unit) {
    NavigationRow(
        stringResource(if (copied) R.string.copied else label),
        onClick = onCopy,
        icon = painterResource(if (copied) SettingsR.drawable.ic_check else SettingsR.drawable.ic_copy),
        chevron = false,
        modifier = Modifier.semantics { if (copied) liveRegion = LiveRegionMode.Polite }.testTag(tag),
    )
}

internal val previewAgents =
    AgentConnections(
        listOf(
            AgentConnection(
                "a1",
                "Work laptop",
                AgentKind.ClaudeCode,
                "Claude Code",
                Instant.parse("2026-12-20T09:00:00Z"),
            ),
            AgentConnection("a2", "Home", AgentKind.Other, "Other"),
        ),
        "https://kheprios.com/mcp",
    )

@Preview
@Composable
private fun AssistantsPreview() {
    KhepriTheme {
        AssistantsContent(
            AssistantsUiState(Editable(previewAgents, previewAgents), Instant.parse("2026-12-20T10:00:00Z")),
            onEvent = {},
            onBack = {},
        )
    }
}
