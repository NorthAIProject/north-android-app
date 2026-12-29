package com.fernandocorreia.khepri.feature.settings.ui.connections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentDataType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDataType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.settings.domain.model.CalendarConnection
import com.fernandocorreia.khepri.feature.settings.domain.model.CalendarSettings
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
import com.fernandocorreia.khepri.feature.settings.ui.edit.EditablePage
import com.fernandocorreia.khepri.feature.settings.ui.edit.InfoLine
import com.fernandocorreia.khepri.feature.settings.ui.edit.ValueRow
import java.util.Locale

@Composable
internal fun CalendarPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CalendarViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CalendarContent(state, viewModel::onEvent, onBack, modifier)
}

/** Off on a server that cannot; the calendar connected and Disconnect; or the MCP server and its token to connect. */
@Composable
internal fun CalendarContent(
    state: CalendarUiState,
    onEvent: (CalendarEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    EditablePage(
        title = stringResource(R.string.calendar),
        editable = state.calendar,
        onBack = onBack,
        onRetry = { onEvent(CalendarEvent.Retry) },
        tag = "calendar-page",
        modifier = modifier,
    ) { settings ->
        val connected = settings.connected
        when {
            !settings.enabled ->
                GroupedSection {
                    InfoLine(
                        stringResource(R.string.calendars_are_not_available_on_this),
                        muted = true,
                        tag = "calendar-off",
                    )
                }
            connected != null -> Connected(connected, working = state.calendar.saving, onEvent)
            else -> Connect(state, onEvent)
        }
    }
}

@Composable
private fun Connected(connected: CalendarConnection, working: Boolean, onEvent: (CalendarEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xl)) {
        GroupedSection(footer = stringResource(R.string.your_coach_reads_upcoming_events_to_plan)) {
            ValueRow(stringResource(R.string.server), connected.endpoint, tag = "calendar-server")
            ValueRow(
                stringResource(R.string.status),
                connected.status.replaceFirstChar { it.titlecase(Locale.ROOT) },
                tag = "calendar-status",
            )
            connected.lastError?.let { InfoLine(it, muted = true, tag = "calendar-problem") }
        }
        GroupedSection {
            NavigationRow(
                stringResource(R.string.disconnect_calendar),
                onClick = { onEvent(CalendarEvent.Disconnect) },
                enabled = !working,
                chevron = false,
                tint = KhepriTheme.colors.destructive,
                modifier = Modifier.testTag("calendar-disconnect"),
            )
        }
    }
}

@Composable
private fun Connect(state: CalendarUiState, onEvent: (CalendarEvent) -> Unit) {
    val working = state.calendar.saving
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xl)) {
        Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
            KhepriTextField(
                value = state.form.endpoint,
                onValueChange = { onEvent(CalendarEvent.EndpointTyped(it)) },
                label = stringResource(R.string.mcp_server_url),
                enabled = !working,
                keyboardOptions = plain(KeyboardType.Uri, ImeAction.Next),
                modifier = Modifier.testTag("calendar-endpoint"),
            )
            KhepriTextField(
                value = state.form.token,
                onValueChange = { onEvent(CalendarEvent.TokenTyped(it)) },
                label = stringResource(R.string.token_if_the_server_needs_one),
                enabled = !working,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = plain(KeyboardType.Password, ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onEvent(CalendarEvent.Connect) }),
                modifier = Modifier.semantics { contentDataType = ContentDataType.None }.testTag("calendar-token"),
            )
            Text(
                stringResource(R.string.a_calendar_you_run_behind_an_mcp_server_2),
                style = MaterialTheme.typography.bodySmall,
                color = KhepriTheme.colors.mutedForeground,
                modifier = Modifier.padding(horizontal = KhepriTheme.spacing.lg),
            )
        }
        Button(
            onClick = { onEvent(CalendarEvent.Connect) },
            enabled = state.canConnect,
            modifier = Modifier.fillMaxWidth().testTag("calendar-connect"),
        ) {
            Text(stringResource(if (working) R.string.connecting else R.string.connect))
        }
    }
}

/** No capitals, no corrections: a URL and a token are typed exactly. */
private fun plain(type: KeyboardType, action: ImeAction) =
    KeyboardOptions(
        capitalization = KeyboardCapitalization.None,
        autoCorrectEnabled = false,
        keyboardType = type,
        imeAction = action,
    )

internal val previewCalendar =
    CalendarSettings(enabled = true, connected = CalendarConnection("https://calendar.example.com/mcp", "ok"))

@Preview
@Composable
private fun CalendarPreview() {
    KhepriTheme {
        CalendarContent(CalendarUiState(Editable(previewCalendar, previewCalendar)), onEvent = {}, onBack = {})
    }
}
