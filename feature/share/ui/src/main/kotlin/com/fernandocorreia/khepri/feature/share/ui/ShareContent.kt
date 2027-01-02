package com.fernandocorreia.khepri.feature.share.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.common.SessionOutlook
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.IconLine
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SheetHeader
import com.fernandocorreia.khepri.core.ui.capture.CaptureComposer
import com.fernandocorreia.khepri.core.ui.capture.CaptureUiState
import com.fernandocorreia.khepri.feature.share.domain.model.SharedItem

@Composable
internal fun ShareContent(
    state: ShareUiState,
    onEvent: (ShareEvent) -> Unit,
    onClose: () -> Unit,
    onReviewSharing: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().imePadding().testTag("share-sheet")) {
        SheetHeader(
            stringResource(R.string.rumosol),
            onCancel = onClose,
            cancel = stringResource(if (state.end == null) R.string.cancel else R.string.done),
        )
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(KhepriTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
        ) {
            val item = state.item
            when {
                state.end != null -> End(state.end)
                item == null -> Waiting()
                item.isEmpty ->
                    Notice(
                        stringResource(R.string.nothing_to_save),
                        stringResource(R.string.rumosol_can_save_links_and_text),
                    )
                state.outlook == SessionOutlook.Reading -> {
                    if (state.isSlow) Notice(stringResource(R.string.rumosol_could_not_be_reached), body = null)
                    Waiting()
                }
                state.outlook == SessionOutlook.Unavailable ->
                    Notice(stringResource(R.string.rumosol_could_not_be_reached), body = null) {
                        OutlinedButton(onRetry, Modifier.testTag("share-retry")) {
                            Text(stringResource(R.string.try_again))
                        }
                    }
                state.outlook != SessionOutlook.SignedIn ->
                    Notice(
                        stringResource(R.string.sign_in_first),
                        stringResource(R.string.open_rumosol_and_sign_in_then_share),
                    )
                state.capture != null -> Sentence(state, state.capture, onEvent, onReviewSharing)
                else -> Form(state, item, onEvent)
            }
        }
    }
}

@Composable
private fun ColumnScope.Form(state: ShareUiState, item: SharedItem, onEvent: (ShareEvent) -> Unit) {
    val isFree = state.saving == null
    val why = state.why.trim().takeIf { it.isNotEmpty() }?.let { stringResource(R.string.why_it_matters_x, it) }
    state.error?.let { ErrorLine(it, "share-error") }
    KhepriTextField(
        value = state.title,
        onValueChange = { onEvent(ShareEvent.Title(it)) },
        label = stringResource(R.string.title),
        enabled = isFree,
        keyboardOptions =
            KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
        modifier = Modifier.testTag("share-title"),
    )
    Shared(item)
    KhepriTextField(
        value = state.why,
        onValueChange = { onEvent(ShareEvent.Why(it)) },
        label = stringResource(R.string.why_it_matters_optional),
        singleLine = false,
        maxLines = 4,
        enabled = isFree,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.testTag("share-why"),
    )
    Text(
        stringResource(R.string.save_to_knowledge_for_your_coach_to_draw),
        style = MaterialTheme.typography.bodySmall,
        color = KhepriTheme.colors.mutedForeground,
    )
    ProminentButton(
        stringResource(R.string.save_to_knowledge),
        onClick = { onEvent(ShareEvent.Save(ShareTo.Knowledge, why)) },
        enabled = state.canSaveToKnowledge,
        loading = state.saving == ShareTo.Knowledge,
        modifier = Modifier.testTag("share-knowledge"),
    )
    OutlinedButton(
        onClick = { onEvent(ShareEvent.Save(ShareTo.Inbox, why)) },
        enabled = isFree,
        modifier = Modifier.fillMaxWidth().testTag("share-inbox"),
    ) {
        Text(stringResource(R.string.save_to_inbox), textAlign = TextAlign.Center)
    }
    if (item.isLoggable) {
        TextButton(
            onClick = { onEvent(ShareEvent.LogInstead) },
            enabled = isFree,
            modifier = Modifier.align(Alignment.CenterHorizontally).testTag("share-log"),
        ) {
            Text(stringResource(R.string.log_it_instead))
        }
    }
}

/** What arrived, so the person can see that it is the right thing. All of it is kept, not only what fits here. */
@Composable
private fun Shared(item: SharedItem) {
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
        item.link?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = KhepriTheme.colors.mutedForeground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (item.text.isNotEmpty()) {
            Text(item.text, style = MaterialTheme.typography.bodyMedium, maxLines = 6, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ColumnScope.Sentence(
    state: ShareUiState,
    capture: CaptureUiState,
    onEvent: (ShareEvent) -> Unit,
    onReviewSharing: () -> Unit,
) {
    CaptureComposer(
        prompt = stringResource(R.string.drank_500_ml_and_slept_7_hours),
        state = capture,
        onEvent = { onEvent(ShareEvent.Capture(it)) },
    )
    if (state.asksConsent) {
        OutlinedButton(onReviewSharing, Modifier.fillMaxWidth().testTag("share-consent")) {
            Text(stringResource(R.string.review_ai_data_sharing), textAlign = TextAlign.Center)
        }
    }
    TextButton(
        onClick = { onEvent(ShareEvent.KeepInstead) },
        enabled = !state.isBusy,
        modifier = Modifier.align(Alignment.CenterHorizontally).testTag("share-back"),
    ) {
        Text(stringResource(R.string.back))
    }
}

@Composable
private fun End(end: ShareEnd) {
    val text =
        when (end) {
            is ShareEnd.Saved ->
                stringResource(
                    if (end.to == ShareTo.Knowledge) R.string.saved_to_knowledge else R.string.saved_to_inbox
                )
            is ShareEnd.Logged ->
                when {
                    end.failed > 0 -> stringResource(R.string.logged_x_x_could_not_be_saved, end.count, end.failed)
                    end.count == 1 -> stringResource(R.string.logged)
                    else -> stringResource(R.string.logged_x_things_2, end.count)
                }
        }
    IconLine(
        text,
        if (end.isWhole) R.drawable.ic_check_circle else R.drawable.ic_warning,
        if (end.isWhole) KhepriTheme.colors.signal else KhepriTheme.colors.warning,
        Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("share-end"),
        style = MaterialTheme.typography.titleMedium,
    )
}

@Composable
private fun Waiting() {
    val spoken = stringResource(R.string.loading)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            Modifier.padding(KhepriTheme.spacing.xl).semantics { contentDescription = spoken },
            color = KhepriTheme.colors.signal,
        )
    }
}

@Composable
private fun Notice(title: String, body: String?, action: (@Composable () -> Unit)? = null) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = KhepriTheme.spacing.lg).testTag("share-notice"),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        if (body != null) {
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = KhepriTheme.colors.mutedForeground,
                textAlign = TextAlign.Center,
            )
        }
        action?.invoke()
    }
}

@Preview
@Composable
private fun SharePreview() {
    KhepriTheme {
        ShareContent(
            ShareUiState(
                SharedItem("https://example.com/squat", "How to squat", ""),
                SessionOutlook.SignedIn,
                title = "How to squat",
            ),
            onEvent = {},
            onClose = {},
            onReviewSharing = {},
            onRetry = {},
        )
    }
}
