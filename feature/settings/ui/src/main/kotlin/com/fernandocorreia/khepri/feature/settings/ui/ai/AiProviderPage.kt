package com.fernandocorreia.khepri.feature.settings.ui.ai

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.settings.domain.model.AiCurrent
import com.fernandocorreia.khepri.feature.settings.domain.model.AiProvider
import com.fernandocorreia.khepri.feature.settings.domain.model.AiSettings
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
import com.fernandocorreia.khepri.feature.settings.ui.edit.EditablePage

@Composable
internal fun AiProviderPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AiProviderViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AiProviderContent(state, viewModel::onEvent, onBack, modifier)
}

/** Off on a server that cannot store keys; the key in use with Change Key and the way back; or Khepri's providers. */
@Composable
internal fun AiProviderContent(
    state: Editable<AiSettings>,
    onEvent: (AiProviderEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    EditablePage(
        title = stringResource(R.string.ai_provider),
        editable = state,
        onBack = onBack,
        onRetry = { onEvent(AiProviderEvent.Retry) },
        tag = "ai-provider-page",
        modifier = modifier,
    ) { settings ->
        val current = settings.current
        when {
            !settings.enabled ->
                GroupedSection {
                    Line(stringResource(R.string.this_server_cannot_store_provider_keys), muted = true, tag = "ai-off")
                }
            current != null -> {
                InUse(settings, current)
                if (current.lastError != null) {
                    GroupedSection(header = stringResource(R.string.last_problem)) {
                        Line(current.lastError.orEmpty(), muted = true, tag = "ai-last-problem")
                    }
                }
                GroupedSection {
                    NavigationRow(
                        stringResource(R.string.change_key),
                        onClick = { onEvent(AiProviderEvent.EditKey) },
                        chevron = false,
                        modifier = Modifier.testTag("ai-change-key"),
                    )
                    NavigationRow(
                        stringResource(R.string.use_khepris_providers),
                        onClick = { onEvent(AiProviderEvent.UseKhepris) },
                        chevron = false,
                        tint = KhepriTheme.colors.destructive,
                        modifier = Modifier.testTag("ai-use-khepris"),
                    )
                }
            }
            else ->
                GroupedSection(footer = stringResource(R.string.bring_a_key_from_a_provider_you_already)) {
                    Line(stringResource(R.string.your_coach_runs_on_khepris_providers), muted = false, tag = "ai-none")
                    NavigationRow(
                        stringResource(R.string.use_my_own_key),
                        onClick = { onEvent(AiProviderEvent.EditKey) },
                        chevron = false,
                        modifier = Modifier.testTag("ai-use-own-key"),
                    )
                }
        }
    }
}

@Composable
private fun InUse(settings: AiSettings, current: AiCurrent) {
    GroupedSection(footer = stringResource(R.string.if_this_provider_refuses_or_runs_out_of)) {
        ValueRow(stringResource(R.string.provider), settings.label(current.provider), tag = "ai-provider")
        ValueRow(stringResource(R.string.key), current.keyHint, tag = "ai-key-hint")
        if (current.model != null) ValueRow(stringResource(R.string.model), current.model.orEmpty(), tag = "ai-model")
        val (tools, color) =
            when (current.supportsTools) {
                true -> stringResource(R.string.supported) to KhepriTheme.colors.mutedForeground
                false -> stringResource(R.string.not_supported) to KhepriTheme.colors.ember
                null -> stringResource(R.string.checking) to KhepriTheme.colors.mutedForeground
            }
        ValueRow(stringResource(R.string.coach_tools), tools, tag = "ai-coach-tools", color = color)
    }
}

/** iOS `LabeledContent`: one element for TalkBack, the label then the value. */
@Composable
private fun ValueRow(label: String, value: String, tag: String, color: Color = KhepriTheme.colors.mutedForeground) {
    GroupedRow(Modifier.testTag(tag)) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            color = KhepriTheme.colors.foreground,
            modifier = Modifier.weight(1f),
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyLarge,
            color = color,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun Line(text: String, muted: Boolean, tag: String) {
    GroupedRow(Modifier.testTag(tag)) {
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = if (muted) KhepriTheme.colors.mutedForeground else KhepriTheme.colors.foreground,
        )
    }
}

internal val previewProviders =
    listOf(
        AiProvider(
            "openrouter",
            "OpenRouter",
            "https://openrouter.ai/api/v1",
            "openai/gpt-4o-mini",
            "sk-or-…",
            "Hundreds of models behind one key.",
        ),
        AiProvider("hermes", "Hermes", null, null, null, "Your own gateway.", requiresBaseUrl = true),
    )

internal val previewAi =
    AiSettings(
        enabled = true,
        providers = previewProviders,
        current = AiCurrent("openrouter", "…9f2c", "openai/gpt-4o-mini", supportsTools = true),
    )

@Preview
@Composable
private fun AiProviderPreview() {
    KhepriTheme { AiProviderContent(Editable(previewAi, previewAi), onEvent = {}, onBack = {}) }
}
