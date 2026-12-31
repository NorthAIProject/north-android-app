package com.fernandocorreia.khepri.feature.crews.ui.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.busy

/** iOS's "Name the crew" alert. It stays, with what was typed, until the crew is made or it is cancelled. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun NewCrewDialog(new: NewCrew, onEvent: (CrewsEvent) -> Unit, modifier: Modifier = Modifier) {
    val focus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = { onEvent(CrewsEvent.CloseNew) },
        confirmButton = {
            TextButton(
                onClick = { onEvent(CrewsEvent.Create) },
                enabled = new.canCreate,
                modifier = Modifier.testTag("new-crew-create"),
            ) {
                Text(stringResource(R.string.create))
            }
        },
        dismissButton = {
            TextButton(
                onClick = { onEvent(CrewsEvent.CloseNew) },
                enabled = !new.creating,
                modifier = Modifier.testTag("new-crew-cancel"),
            ) {
                Text(stringResource(R.string.cancel))
            }
        },
        // A dialog is its own window: the activity's resource-id switch does not reach it.
        modifier = modifier.semantics { testTagsAsResourceId = true },
        title = { Text(stringResource(R.string.name_the_crew)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()).busy(new.creating),
                verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
            ) {
                KhepriTextField(
                    value = new.name,
                    onValueChange = { onEvent(CrewsEvent.Name(it)) },
                    label = stringResource(R.string.e_g_morning_runners),
                    modifier = Modifier.focusRequester(focus).testTag("new-crew-name"),
                    keyboardOptions =
                        KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onEvent(CrewsEvent.Create) }),
                )
                new.error?.let { ErrorLine(it, "new-crew-error") }
            }
        },
        containerColor = KhepriTheme.colors.surface,
        titleContentColor = KhepriTheme.colors.foreground,
    )
    LaunchedEffect(focus) { focus.requestFocus() }
}

@Preview
@Composable
private fun NewCrewPreview() {
    KhepriTheme { NewCrewDialog(NewCrew("Morning runners"), onEvent = {}) }
}
