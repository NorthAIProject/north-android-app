package com.fernandocorreia.khepri.feature.checkins.ui.inbox

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionPage
import com.fernandocorreia.khepri.feature.checkins.domain.model.Inbox
import com.fernandocorreia.khepri.feature.checkins.domain.model.InboxFiling
import com.fernandocorreia.khepri.feature.checkins.domain.model.InboxItem
import com.fernandocorreia.khepri.feature.checkins.domain.model.InboxSuggestion

@Composable
fun InboxScreen(viewModel: InboxViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    InboxContent(state, viewModel::onEvent, modifier)
}

@Composable
fun InboxContent(state: InboxUiState, onEvent: (InboxEvent) -> Unit, modifier: Modifier = Modifier) {
    SectionPage(
        title = if (state.open > 0) stringResource(R.string.inbox_x, state.open) else stringResource(R.string.inbox),
        page = state.page,
        onBack = { onEvent(InboxEvent.Back) },
        onRefresh = { onEvent(InboxEvent.Refresh) },
        tag = "inbox",
        modifier = modifier.imePadding(),
    ) { inbox ->
        AddToInbox(state, onEvent)
        state.error?.let { ErrorLine(it, "inbox-error") }
        if (inbox.items.isEmpty()) {
            Text(
                stringResource(R.string.nothing_waiting),
                style = MaterialTheme.typography.bodyMedium,
                color = KhepriTheme.colors.mutedForeground,
                modifier = Modifier.padding(horizontal = KhepriTheme.spacing.lg).testTag("inbox-empty"),
            )
        } else {
            GroupedSection {
                inbox.items.forEach { item ->
                    key(item.id) {
                        InboxRow(
                            item,
                            hasGoals = state.goals.isNotEmpty(),
                            enabled = item.id !in state.leaving,
                            onEvent = onEvent,
                        )
                    }
                }
            }
        }
    }
    state.choosingGoalFor?.let { id ->
        GoalQuestion(
            state.goals,
            onPick = { onEvent(InboxEvent.File(id, InboxFiling.Goal(it))) },
            onDismiss = { onEvent(InboxEvent.CloseGoals) },
        )
    }
}

@Composable
private fun AddToInbox(state: InboxUiState, onEvent: (InboxEvent) -> Unit) {
    val focus = LocalFocusManager.current
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
        KhepriTextField(
            value = state.text,
            onValueChange = { onEvent(InboxEvent.Text(it)) },
            label = stringResource(R.string.a_thought_a_link_something_that_happened),
            singleLine = false,
            maxLines = 6,
            enabled = !state.saving,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.testTag("inbox-text"),
        )
        ProminentButton(
            stringResource(R.string.save_to_inbox),
            onClick = {
                // The keyboard goes here: a quick save switches the field off and on again too fast to do it.
                focus.clearFocus()
                onEvent(InboxEvent.Save)
            },
            loading = state.saving,
            enabled = state.canSave,
            modifier = Modifier.testTag("inbox-save"),
        )
        Text(
            stringResource(R.string.the_coach_suggests_where_each_thing),
            style = MaterialTheme.typography.bodySmall,
            color = KhepriTheme.colors.mutedForeground,
            modifier = Modifier.padding(horizontal = KhepriTheme.spacing.lg),
        )
    }
}

@Preview
@Composable
private fun InboxPreview() {
    KhepriTheme { InboxContent(InboxUiState(PageState(Loadable.Content(previewInbox))), onEvent = {}) }
}

internal val previewInbox =
    Inbox(
        listOf(
            InboxItem(
                "ran",
                "Ran 12 km, the knee felt fine",
                InboxSuggestion(InboxFiling.Goal("g1", "Run a half marathon"), "It is progress on your half marathon."),
            ),
            InboxItem(
                "zone",
                "Zone 2 should feel easy enough to talk",
                InboxSuggestion(InboxFiling.Knowledge("Zone 2"), "It is worth keeping for later."),
            ),
            InboxItem("link", "https://example.com/zone-2, read later", suggestion = null),
        ),
        open = 3,
    )
