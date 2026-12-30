package com.fernandocorreia.khepri.feature.settings.ui.connections

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.common.HealthAccess
import com.fernandocorreia.khepri.core.common.HealthAvailability
import com.fernandocorreia.khepri.core.common.HealthLink
import com.fernandocorreia.khepri.core.common.HealthSyncReport
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.CollectEffects
import com.fernandocorreia.khepri.core.ui.DialogAnswer
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.QuestionDialog
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SwitchRow
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.relativeTime
import com.fernandocorreia.khepri.core.ui.rememberHealthAsk
import com.fernandocorreia.khepri.core.ui.rememberHealthInstall
import com.fernandocorreia.khepri.core.ui.rememberHealthSettings
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
import com.fernandocorreia.khepri.feature.settings.ui.edit.EditablePage
import com.fernandocorreia.khepri.feature.settings.ui.edit.ErrorRow
import com.fernandocorreia.khepri.feature.settings.ui.edit.InfoLine
import com.fernandocorreia.khepri.feature.settings.ui.edit.ValueRow
import java.time.Instant

@Composable
internal fun HealthConnectPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HealthConnectViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val ask = rememberHealthAsk { viewModel.onEvent(HealthConnectEvent.Answered) }
    CollectEffects(viewModel.effects) { ask(it) }
    LifecycleResumeEffect(viewModel) {
        viewModel.onEvent(HealthConnectEvent.Resumed)
        onPauseOrDispose {}
    }
    HealthConnectContent(
        state,
        viewModel::onEvent,
        onChoose = rememberHealthSettings(),
        onInstall = rememberHealthInstall(),
        onBack = onBack,
        modifier = modifier,
    )
}

/** The switch and its syncs; or the way to Health Connect on a phone that has none yet; or that it cannot have one. */
@Composable
internal fun HealthConnectContent(
    state: HealthConnectUiState,
    onEvent: (HealthConnectEvent) -> Unit,
    onChoose: () -> Unit,
    onInstall: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Both are read from the phone and come within a frame or two; until then a spinner, not a switch that jumps.
    val link = state.link.takeIf { state.page.availability != null }
    EditablePage(
        title = stringResource(R.string.health_connect),
        editable = Editable(link, link),
        onBack = onBack,
        onRetry = {},
        tag = "health-connect-page",
        modifier = modifier,
    ) { shown ->
        when (state.page.availability) {
            HealthAvailability.Available -> Available(shown, state, onEvent, onChoose)
            HealthAvailability.NeedsInstall ->
                GroupedSection(footer = stringResource(R.string.install_health_connect_footer)) {
                    NavigationRow(
                        stringResource(R.string.install_health_connect),
                        onClick = onInstall,
                        chevron = false,
                        modifier = Modifier.testTag("health-connect-install"),
                    )
                }
            HealthAvailability.Unavailable,
            null ->
                GroupedSection {
                    InfoLine(
                        stringResource(R.string.health_connect_is_not_available),
                        muted = true,
                        tag = "health-connect-unavailable",
                    )
                }
        }
        state.page.error?.let { ErrorRow(it) }
    }
    // A confirmation brought back after process death waits for the switch it is about.
    if (state.page.confirming && link?.enabled == true) StopDialog(onEvent)
}

@Composable
private fun Available(
    link: HealthLink,
    state: HealthConnectUiState,
    onEvent: (HealthConnectEvent) -> Unit,
    onChoose: () -> Unit,
) {
    val page = state.page
    GroupedSection(footer = stringResource(R.string.health_connect_footer)) {
        SwitchRow(
            stringResource(R.string.sync_health_connect),
            checked = link.enabled,
            onCheckedChange = { on -> onEvent(if (on) HealthConnectEvent.TurnOn else HealthConnectEvent.AskStop) },
            enabled = !page.working,
            modifier = Modifier.testTag("health-connect-switch"),
        )
        if (link.enabled) {
            val last = link.lastSync
            if (page.syncing || last != null) {
                ValueRow(
                    stringResource(R.string.last_sync),
                    if (page.syncing || last == null) stringResource(R.string.syncing)
                    else relativeTime(last.at, state.now, appLocale()),
                    tag = "health-connect-last-sync",
                )
            }
            page.access?.inBackground?.let { isAllowed ->
                ValueRow(
                    stringResource(R.string.sync_with_rumosol_closed),
                    stringResource(if (isAllowed) R.string.on else R.string.off),
                    tag = "health-connect-background",
                )
            }
            NavigationRow(
                stringResource(R.string.sync_now),
                onClick = { onEvent(HealthConnectEvent.Sync) },
                chevron = false,
                enabled = !page.working,
                modifier = Modifier.testTag("health-connect-sync"),
            )
        }
    }
    if (state.nothingAllowed) {
        GroupedSection {
            InfoLine(
                stringResource(R.string.health_connect_nothing_allowed),
                muted = false,
                tag = "health-connect-nothing-allowed",
            )
        }
    } else if (link.enabled && page.access?.hasNewKinds == true) {
        GroupedSection(footer = stringResource(R.string.allow_new_health_data_footer)) {
            NavigationRow(
                stringResource(R.string.allow_new_health_data),
                onClick = { onEvent(HealthConnectEvent.AllowNew) },
                chevron = false,
                enabled = !page.working,
                modifier = Modifier.testTag("health-connect-allow-new"),
            )
        }
    }
    GroupedSection(footer = stringResource(R.string.in_health_connect_app_permissions)) {
        NavigationRow(
            stringResource(R.string.choose_what_rumosol_reads),
            onClick = onChoose,
            chevron = false,
            modifier = Modifier.testTag("health-connect-choose"),
        )
    }
}

@Composable
private fun StopDialog(onEvent: (HealthConnectEvent) -> Unit) {
    QuestionDialog(
        title = stringResource(R.string.stop_syncing_health_connect),
        text = stringResource(R.string.deleting_removes_the_heart_rate_sleep_2),
        onDismiss = { onEvent(HealthConnectEvent.CancelStop) },
        confirm = {
            DialogAnswer(
                stringResource(R.string.stop_syncing),
                tag = "health-connect-stop",
                onClick = { onEvent(HealthConnectEvent.Stop) },
            )
            DialogAnswer(
                stringResource(R.string.stop_and_delete_synced_data),
                tag = "health-connect-stop-delete",
                onClick = { onEvent(HealthConnectEvent.StopAndDelete) },
                destructive = true,
            )
        },
        dismiss = {
            DialogAnswer(
                stringResource(R.string.cancel),
                tag = "health-connect-stop-cancel",
                onClick = { onEvent(HealthConnectEvent.CancelStop) },
            )
        },
    )
}

internal val previewHealth =
    HealthConnectUiState(
        HealthLink(enabled = true, HealthSyncReport(Instant.parse("2026-12-20T09:00:00Z"), 240, 3)),
        HealthPageState(
            HealthAvailability.Available,
            HealthAccess(anythingAllowed = true, hasNewKinds = false, inBackground = true),
        ),
        now = Instant.parse("2026-12-20T10:00:00Z"),
    )

@Preview
@Composable
private fun HealthConnectPreview() {
    KhepriTheme { HealthConnectContent(previewHealth, onEvent = {}, onChoose = {}, onInstall = {}, onBack = {}) }
}
