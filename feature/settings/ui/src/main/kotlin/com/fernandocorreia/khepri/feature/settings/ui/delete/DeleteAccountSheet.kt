package com.fernandocorreia.khepri.feature.settings.ui.delete

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.description

@Composable
internal fun DeleteAccountSheet(modifier: Modifier = Modifier, viewModel: DeleteAccountViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    DeleteAccountContent(state, viewModel::onEvent, modifier)
}

/** The warning, the email typed as the confirmation, the reason a delete was refused, then Cancel and Delete. */
@Composable
internal fun DeleteAccountContent(
    state: DeleteAccountUiState,
    onEvent: (DeleteAccountEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    Column(
        modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = KhepriTheme.spacing.lg)
            .padding(bottom = KhepriTheme.spacing.lg)
            .testTag("delete-account-sheet"),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
    ) {
        Text(
            stringResource(R.string.delete_account),
            style = MaterialTheme.typography.titleLarge,
            color = KhepriTheme.colors.foreground,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(R.string.this_erases_your_goals_check_ins),
            style = MaterialTheme.typography.bodyLarge,
            color = KhepriTheme.colors.foreground,
        )
        KhepriTextField(
            value = state.typed,
            onValueChange = { onEvent(DeleteAccountEvent.Typed(it)) },
            label = stringResource(R.string.type_your_email_to_confirm),
            placeholder = state.email,
            enabled = !state.deleting,
            keyboardOptions =
                KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Done,
                ),
            keyboardActions = KeyboardActions(onDone = { keyboard?.hide() }),
            modifier = Modifier.testTag("delete-account-email"),
        )
        Problem(state.error, state.canRetry) { onEvent(DeleteAccountEvent.Retry) }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = { onEvent(DeleteAccountEvent.Cancel) },
                enabled = !state.deleting,
                modifier = Modifier.testTag("delete-account-cancel"),
            ) {
                Text(stringResource(R.string.cancel))
            }
            DeleteButton(state) { onEvent(DeleteAccountEvent.Delete) }
        }
    }
}

@Composable
private fun DeleteButton(state: DeleteAccountUiState, onDelete: () -> Unit) {
    Button(
        onClick = onDelete,
        enabled = state.canDelete,
        colors =
            ButtonDefaults.buttonColors(
                containerColor = KhepriTheme.colors.destructive,
                contentColor = KhepriTheme.colors.primaryForeground,
            ),
        modifier = Modifier.testTag("delete-account-confirm"),
    ) {
        if (state.deleting) {
            CircularProgressIndicator(
                strokeWidth = 2.dp,
                color = KhepriTheme.colors.primaryForeground,
                modifier = Modifier.size(18.dp),
            )
        }
        Text(stringResource(R.string.delete), Modifier.padding(start = if (state.deleting) 8.dp else 0.dp))
    }
}

@Composable
private fun Problem(error: AppError?, canRetry: Boolean, onRetry: () -> Unit) {
    val shown = error?.takeUnless { it is AppError.SignedOut } ?: return
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
        Text(
            shown.description(),
            style = MaterialTheme.typography.bodyMedium,
            color = KhepriTheme.colors.destructive,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("delete-account-error"),
        )
        if (canRetry) {
            TextButton(onClick = onRetry, modifier = Modifier.testTag("delete-account-retry")) {
                Text(stringResource(R.string.try_again))
            }
        }
    }
}

@Preview
@Composable
private fun DeleteAccountPreview() {
    KhepriTheme {
        DeleteAccountContent(
            DeleteAccountUiState(email = "ana@example.com", typed = "ANA@example.com"),
            onEvent = {},
        )
    }
}
