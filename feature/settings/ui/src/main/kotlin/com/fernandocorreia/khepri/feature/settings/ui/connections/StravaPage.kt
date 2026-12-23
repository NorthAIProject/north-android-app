package com.fernandocorreia.khepri.feature.settings.ui.connections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.DeepLinkParser
import com.fernandocorreia.khepri.core.navigation.ScreenAsk
import com.fernandocorreia.khepri.core.navigation.ui.ConsumeAsks
import com.fernandocorreia.khepri.core.ui.CollectEffects
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.relativeTime
import com.fernandocorreia.khepri.core.ui.rememberSignInTab
import com.fernandocorreia.khepri.feature.settings.domain.model.StravaConnectResult
import com.fernandocorreia.khepri.feature.settings.domain.model.StravaStatus
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
import com.fernandocorreia.khepri.feature.settings.ui.edit.EditablePage
import com.fernandocorreia.khepri.feature.settings.ui.edit.ErrorRow
import com.fernandocorreia.khepri.feature.settings.ui.edit.InfoLine
import com.fernandocorreia.khepri.feature.settings.ui.edit.ValueRow
import java.time.Instant

@Composable
internal fun StravaPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: StravaViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // The sign-in answers here from an Auth Tab, and as a link from a browser that only has Custom Tabs.
    val signIn = rememberSignInTab { address ->
        val back = DeepLinkParser.parse(address.toString()) as? AppDestination.StravaReturn
        if (back != null) viewModel.onEvent(StravaEvent.Returned(back.result))
    }
    ConsumeAsks(pick = { it as? ScreenAsk.StravaReturned }) { viewModel.onEvent(StravaEvent.Returned(it.result)) }
    CollectEffects(viewModel.effects) { if (!signIn(it)) viewModel.onEvent(StravaEvent.NotOpened) }
    LifecycleResumeEffect(viewModel) {
        viewModel.onEvent(StravaEvent.Resumed)
        onPauseOrDispose { viewModel.onEvent(StravaEvent.Paused) }
    }
    StravaContent(state, viewModel::onEvent, onBack, modifier)
}

/** Off on a server without Strava; connected, with its syncs; or Connect Strava. How a sign-in ended goes under it. */
@Composable
internal fun StravaContent(
    state: StravaUiState,
    onEvent: (StravaEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    EditablePage(
        title = stringResource(R.string.strava),
        editable = state.status,
        onBack = onBack,
        onRetry = { onEvent(StravaEvent.Retry) },
        tag = "strava-page",
        modifier = modifier,
        refreshing = state.page.refreshing,
        onRefresh = { onEvent(StravaEvent.Refresh) },
    ) { status ->
        val working = state.status.saving
        when {
            !status.configured ->
                GroupedSection {
                    InfoLine(
                        stringResource(R.string.strava_is_not_set_up_on_this_server),
                        muted = true,
                        tag = "strava-off",
                    )
                }
            status.unavailable ->
                GroupedSection {
                    InfoLine(stringResource(R.string.could_not_load), muted = true, tag = "strava-unavailable")
                }
            status.connected -> Connected(status, state.now, working, onEvent)
            else -> {
                GroupedSection(footer = stringResource(R.string.opens_strava_to_sign_in_your_runs_and)) {
                    NavigationRow(
                        stringResource(R.string.connect_strava),
                        onClick = { onEvent(StravaEvent.Connect) },
                        chevron = false,
                        enabled = !working && !state.page.opening,
                        modifier = Modifier.testTag("strava-connect"),
                    )
                }
                // One reason at a time: a reload that failed shows its own.
                if (state.status.error == null) state.page.result?.message()?.let { ErrorRow(it) }
            }
        }
    }
    // A confirmation brought back after process death waits for the status it is about.
    if (state.page.confirming && state.status.value?.connected == true) {
        DisconnectDialog(
            onConfirm = { onEvent(StravaEvent.Disconnect) },
            onDismiss = { onEvent(StravaEvent.CancelDisconnect) },
        )
    }
}

@Composable
private fun Connected(status: StravaStatus, now: Instant, working: Boolean, onEvent: (StravaEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xl)) {
        GroupedSection(footer = stringResource(R.string.strava_import_footer)) {
            ValueRow(
                stringResource(R.string.status),
                stringResource(if (status.syncPending) R.string.syncing else R.string.connected),
                tag = "strava-status",
            )
            status.lastSyncedAt?.let {
                ValueRow(
                    stringResource(R.string.last_sync),
                    relativeTime(it, now, appLocale()),
                    tag = "strava-last-sync",
                )
            }
            status.lastSyncError?.let { SyncProblem(it) }
        }
        GroupedSection {
            NavigationRow(
                stringResource(R.string.sync_now),
                onClick = { onEvent(StravaEvent.Sync) },
                chevron = false,
                enabled = !working && !status.syncPending,
                modifier = Modifier.testTag("strava-sync"),
            )
            NavigationRow(
                stringResource(R.string.disconnect_strava),
                onClick = { onEvent(StravaEvent.AskDisconnect) },
                chevron = false,
                tint = KhepriTheme.colors.destructive,
                enabled = !working,
                modifier = Modifier.testTag("strava-disconnect"),
            )
        }
    }
}

/** Why the last sync failed, in the server's words. */
@Composable
private fun SyncProblem(reason: String) {
    GroupedRow(Modifier.testTag("strava-sync-problem")) {
        Icon(
            painterResource(R.drawable.ic_error),
            contentDescription = null,
            tint = KhepriTheme.colors.mutedForeground,
            modifier = Modifier.size(20.dp),
        )
        Text(reason, style = MaterialTheme.typography.bodySmall, color = KhepriTheme.colors.mutedForeground)
    }
}

/** Nothing for a sign-in that worked: the page says it by being connected. */
@Composable
private fun StravaConnectResult.message(): String? =
    when (this) {
        StravaConnectResult.Connected -> null
        StravaConnectResult.Cancelled -> stringResource(R.string.strava_was_not_connected)
        StravaConnectResult.Expired -> stringResource(R.string.that_took_too_long_try_connecting_again)
        StravaConnectResult.Failed -> stringResource(R.string.strava_did_not_connect_try_again_in_a)
    }

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun DisconnectDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        // A dialog is its own window: the activity's resource-id switch does not reach it.
        modifier = Modifier.semantics { testTagsAsResourceId = true },
        title = { Text(stringResource(R.string.disconnect_strava_2)) },
        text = { Text(stringResource(R.string.activities_already_imported_stay_in_your)) },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag("strava-disconnect-confirm")) {
                Text(stringResource(R.string.disconnect), color = KhepriTheme.colors.destructive)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        containerColor = KhepriTheme.colors.card,
    )
}

internal val previewStrava =
    StravaStatus(
        configured = true,
        connected = true,
        syncPending = false,
        lastSyncedAt = Instant.parse("2026-12-20T09:00:00Z"),
    )

@Preview
@Composable
private fun StravaPreview() {
    KhepriTheme {
        StravaContent(
            StravaUiState(Editable(previewStrava, previewStrava), now = Instant.parse("2026-12-20T10:00:00Z")),
            onEvent = {},
            onBack = {},
        )
    }
}
