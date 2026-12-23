package com.fernandocorreia.khepri.feature.auth.ui.sharing

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionTopBar
import com.fernandocorreia.khepri.core.ui.SwitchRow
import com.fernandocorreia.khepri.core.ui.description
import com.fernandocorreia.khepri.feature.auth.domain.model.ConsentChoice
import com.fernandocorreia.khepri.feature.auth.ui.consent.AiConsentDisclosure

@Composable
internal fun AiDataSharingPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AiDataSharingViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AiDataSharingContent(state, viewModel::onEvent, onBack, modifier)
}

/**
 * iOS `AIConsentSettings`: the disclosure with the server's recipients, then "Allow AI data sharing" (off limits while
 * saving or before the answer is known) and its footer, or the last error in the footer's place.
 */
@Composable
internal fun AiDataSharingContent(
    state: AiDataSharingUiState,
    onEvent: (AiDataSharingEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize().testTag("ai-data-sharing-page"),
        containerColor = KhepriTheme.colors.background,
        topBar = { SectionTopBar(stringResource(R.string.ai_data_sharing), onBack = onBack) },
    ) { padding ->
        Column(
            Modifier.fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = KhepriTheme.spacing.lg)
                .padding(top = KhepriTheme.spacing.sm, bottom = KhepriTheme.spacing.xl),
            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xl),
        ) {
            GroupedSection {
                AiConsentDisclosure(
                    state.recipients,
                    Modifier.fillMaxWidth().background(KhepriTheme.colors.surface).padding(KhepriTheme.spacing.lg),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
                GroupedSection {
                    SwitchRow(
                        label = stringResource(R.string.allow_ai_data_sharing),
                        checked = state.allowed,
                        onCheckedChange = { onEvent(AiDataSharingEvent.Allow(it)) },
                        enabled = state.canAnswer,
                        modifier = Modifier.testTag("ai-consent-toggle"),
                    )
                }
                Footer(state.error, state.canRetry) { onEvent(AiDataSharingEvent.Retry) }
            }
        }
    }
}

@Composable
private fun Footer(error: AppError?, canRetry: Boolean, onRetry: () -> Unit) {
    val shown = error?.takeUnless { it is AppError.SignedOut }
    Column(Modifier.padding(horizontal = KhepriTheme.spacing.lg)) {
        if (shown == null) {
            Text(
                stringResource(R.string.when_this_is_off_ai_features_stay_off),
                style = MaterialTheme.typography.bodySmall,
                color = KhepriTheme.colors.mutedForeground,
            )
        } else {
            Text(
                shown.description(),
                style = MaterialTheme.typography.bodySmall,
                color = KhepriTheme.colors.destructive,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("ai-data-sharing-error"),
            )
            if (canRetry) {
                TextButton(onClick = onRetry, modifier = Modifier.testTag("ai-data-sharing-retry")) {
                    Text(stringResource(R.string.try_again))
                }
            }
        }
    }
}

@Preview
@Composable
private fun AiDataSharingPreview() {
    KhepriTheme {
        AiDataSharingContent(
            AiDataSharingUiState(recipients = listOf("Anthropic", "Google"), choice = ConsentChoice.Allowed),
            onEvent = {},
            onBack = {},
        )
    }
}
