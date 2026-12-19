package com.fernandocorreia.khepri.feature.settings.ui.account

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.settings.domain.model.CoachingTone
import com.fernandocorreia.khepri.feature.settings.domain.model.Profile
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
import com.fernandocorreia.khepri.feature.settings.ui.edit.EditablePage

@Composable
internal fun AccountPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AccountViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AccountContent(state, viewModel::onEvent, onBack, modifier)
}

/**
 * The name, the read-only email, and the time zone with the phone's offered when it differs (iOS `ProfileSettings`).
 */
@Composable
internal fun AccountContent(
    state: AccountUiState,
    onEvent: (AccountEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    EditablePage(
        title = stringResource(R.string.account),
        editable = state.profile,
        onBack = onBack,
        onRetry = { onEvent(AccountEvent.Retry) },
        tag = "account-page",
        modifier = modifier,
        onSave = { onEvent(AccountEvent.Save) },
    ) { profile ->
        KhepriTextField(
            value = profile.displayName,
            onValueChange = { onEvent(AccountEvent.NameChanged(it)) },
            label = stringResource(R.string.name),
            keyboardOptions =
                KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            modifier = Modifier.testTag("account-name"),
        )
        GroupedSection { ValueRow(stringResource(R.string.email), profile.email) }
        GroupedSection(footer = stringResource(R.string.check_ins_reminders_and_reports_follow)) {
            ValueRow(stringResource(R.string.time_zone), profile.timezone)
            if (state.offersDeviceZone) {
                NavigationRow(
                    label = stringResource(R.string.use_this_phones_x, state.deviceZone),
                    onClick = { onEvent(AccountEvent.UseDeviceZone) },
                    chevron = false,
                    tint = KhepriTheme.colors.signal,
                    modifier = Modifier.testTag("account-use-device-zone"),
                )
            }
        }
    }
}

/** iOS `LabeledContent`: a label with its value at the end, read as one element. */
@Composable
private fun ValueRow(label: String, value: String) {
    GroupedRow {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = KhepriTheme.colors.foreground)
        Text(
            value,
            style = MaterialTheme.typography.bodyLarge,
            color = KhepriTheme.colors.mutedForeground,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

internal val previewProfile =
    Profile(
        email = "ana.moreira@example.com",
        displayName = "Ana Moreira",
        timezone = "America/New_York",
        locale = "en",
        coachingStyle = "Be direct. Skip pep talks. Challenge me.",
        coachingTone = CoachingTone.Direct,
    )

@Preview
@Composable
private fun AccountPreview() {
    KhepriTheme {
        AccountContent(
            AccountUiState(Editable(previewProfile, previewProfile), deviceZone = "Europe/Lisbon"),
            onEvent = {},
            onBack = {},
        )
    }
}
