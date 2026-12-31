package com.fernandocorreia.khepri.feature.crews.ui.join

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.navigation.ui.HoldSheet
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SheetHeader
import com.fernandocorreia.khepri.core.ui.Waiting
import com.fernandocorreia.khepri.feature.crews.domain.model.Crew
import com.fernandocorreia.khepri.feature.crews.ui.components.people
import com.fernandocorreia.khepri.feature.crews.ui.components.previewCrew

/** Whether to join the crew behind a link. Only an answer closes it: a swipe would leave the question open. */
@Composable
fun JoinCrewSheet(viewModel: JoinCrewViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HoldSheet(held = true, onBack = { viewModel.onEvent(JoinCrewEvent.Close) })
    JoinCrewContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun JoinCrewContent(
    state: JoinCrewUiState,
    onEvent: (JoinCrewEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().testTag("join-crew")) {
        SheetHeader(
            stringResource(R.string.join_a_crew),
            onCancel = { onEvent(JoinCrewEvent.Close) },
            canCancel = !state.joining,
            cancel = stringResource(if (state.isOver) R.string.close else R.string.cancel),
        )
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(KhepriTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
        ) {
            val crew = state.crew
            when {
                crew != null -> Question(crew, state, onEvent)
                state.error != null -> NoCrew(state.error, state.isOver, onEvent)
                else -> Waiting("join-crew-loading")
            }
        }
    }
}

@Composable
private fun ColumnScope.Question(crew: Crew, state: JoinCrewUiState, onEvent: (JoinCrewEvent) -> Unit) {
    Column(
        // The crew arrives after the sheet has opened, so TalkBack says it.
        Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }.testTag("join-crew-name"),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs),
    ) {
        Text(crew.name, style = MaterialTheme.typography.headlineSmall)
        Text(
            people(crew.members),
            style = MaterialTheme.typography.bodyMedium,
            color = KhepriTheme.colors.mutedForeground,
        )
    }
    state.error?.let { ErrorLine(it, "join-crew-error") }
    if (!state.isOver) {
        Text(
            stringResource(R.string.what_the_crew_will_see),
            style = MaterialTheme.typography.bodyMedium,
            color = KhepriTheme.colors.mutedForeground,
        )
        ProminentButton(
            stringResource(R.string.join),
            onClick = { onEvent(JoinCrewEvent.Join) },
            modifier = Modifier.testTag("join-crew-join"),
            loading = state.joining,
        )
    }
}

@Composable
private fun NoCrew(error: AppError, isOver: Boolean, onEvent: (JoinCrewEvent) -> Unit) {
    if (error is AppError.NotFound) {
        Text(
            stringResource(R.string.this_link_leads_to_no_crew),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("join-crew-none"),
            style = MaterialTheme.typography.bodyMedium,
        )
    } else {
        ErrorLine(
            error,
            "join-crew-error",
            onRetry = if (isOver) null else ({ onEvent(JoinCrewEvent.TryAgain) }),
        )
    }
}

@Preview
@Composable
private fun JoinCrewPreview() {
    KhepriTheme { JoinCrewContent(JoinCrewUiState(previewCrew), onEvent = {}) }
}
