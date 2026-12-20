package com.fernandocorreia.khepri.feature.settings.ui.ai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.description
import com.fernandocorreia.khepri.feature.settings.domain.model.AiSettings
import com.fernandocorreia.khepri.feature.settings.ui.edit.ChoiceRow

@Composable
internal fun AiKeySheet(modifier: Modifier = Modifier, viewModel: AiKeyViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AiKeyContent(state, viewModel::onEvent, modifier)
}

/** "Your Key": the providers, the key, the model and (for a gateway) the base URL, the reason a save was refused. */
@Composable
internal fun AiKeyContent(state: AiKeyUiState, onEvent: (AiKeyEvent) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = KhepriTheme.spacing.lg)
            .padding(bottom = KhepriTheme.spacing.lg)
            .testTag("ai-key-sheet"),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
    ) {
        Text(
            stringResource(R.string.your_key),
            style = MaterialTheme.typography.titleLarge,
            color = KhepriTheme.colors.foreground,
            modifier = Modifier.semantics { heading() },
        )
        val settings = state.settings
        when {
            settings != null -> Form(settings, state, onEvent)
            state.error == null ->
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = KhepriTheme.colors.signal,
                        modifier = Modifier.testTag("ai-key-loading"),
                    )
                }
        }
        Problem(state.error, state.canRetry) { onEvent(AiKeyEvent.Retry) }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = { onEvent(AiKeyEvent.Cancel) },
                enabled = !state.saving,
                modifier = Modifier.testTag("ai-key-cancel"),
            ) {
                Text(stringResource(R.string.cancel))
            }
            Button(
                onClick = { onEvent(AiKeyEvent.Save) },
                enabled = state.canSave,
                modifier = Modifier.testTag("ai-key-save"),
            ) {
                if (state.saving) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = KhepriTheme.colors.primaryForeground,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(stringResource(R.string.save), Modifier.padding(start = if (state.saving) 8.dp else 0.dp))
            }
        }
    }
}

@Composable
private fun Form(settings: AiSettings, state: AiKeyUiState, onEvent: (AiKeyEvent) -> Unit) {
    val chosen = state.chosen
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg)) {
        GroupedSection(Modifier.selectableGroup(), header = stringResource(R.string.provider)) {
            settings.providers.forEach { provider ->
                ChoiceRow(
                    label = provider.label,
                    detail = provider.note,
                    selected = provider.name == state.provider,
                    onClick = { onEvent(AiKeyEvent.Pick(provider.name)) },
                    modifier = Modifier.testTag("ai-key-provider-${provider.name}"),
                )
            }
        }
        KhepriTextField(
            value = state.apiKey,
            onValueChange = { onEvent(AiKeyEvent.KeyTyped(it)) },
            label = stringResource(R.string.api_key),
            placeholder = chosen?.keyHint,
            enabled = !state.saving,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = plain(KeyboardType.Password),
            modifier = Modifier.testTag("ai-key-field"),
        )
        KhepriTextField(
            value = state.model,
            onValueChange = { onEvent(AiKeyEvent.ModelTyped(it)) },
            label = stringResource(R.string.model_optional),
            placeholder = chosen?.defaultModel,
            enabled = !state.saving,
            keyboardOptions = plain(KeyboardType.Ascii, last = chosen?.requiresBaseUrl != true),
            keyboardActions = KeyboardActions(onDone = { onEvent(AiKeyEvent.Save) }),
            modifier = Modifier.testTag("ai-key-model"),
        )
        if (chosen?.requiresBaseUrl == true) {
            KhepriTextField(
                value = state.baseUrl,
                onValueChange = { onEvent(AiKeyEvent.BaseUrlTyped(it)) },
                label = stringResource(R.string.base_url),
                placeholder = chosen.baseUrl,
                enabled = !state.saving,
                keyboardOptions = plain(KeyboardType.Uri, last = true),
                keyboardActions = KeyboardActions(onDone = { onEvent(AiKeyEvent.Save) }),
                modifier = Modifier.testTag("ai-key-base-url"),
            )
        }
    }
}

/** No capitals, no corrections: a key, a model id and a URL are typed exactly. */
private fun plain(type: KeyboardType, last: Boolean = false) =
    KeyboardOptions(
        capitalization = KeyboardCapitalization.None,
        autoCorrectEnabled = false,
        keyboardType = type,
        imeAction = if (last) ImeAction.Done else ImeAction.Next,
    )

@Composable
private fun Problem(error: AppError?, canRetry: Boolean, onRetry: () -> Unit) {
    val shown = error?.takeUnless { it is AppError.SignedOut } ?: return
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
        Text(
            shown.description(),
            style = MaterialTheme.typography.bodyMedium,
            color = KhepriTheme.colors.destructive,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("ai-key-error"),
        )
        if (canRetry) {
            TextButton(onClick = onRetry, modifier = Modifier.testTag("ai-key-retry")) {
                Text(stringResource(R.string.try_again))
            }
        }
    }
}

@Preview
@Composable
private fun AiKeyPreview() {
    KhepriTheme { AiKeyContent(AiKeyUiState().opened(previewAi), onEvent = {}) }
}
