package com.fernandocorreia.khepri.feature.friends.ui.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.PageFrame
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionTopBar
import com.fernandocorreia.khepri.core.ui.StalenessLine
import com.fernandocorreia.khepri.core.ui.groupedShape
import com.fernandocorreia.khepri.feature.friends.domain.model.WorkoutPage
import com.fernandocorreia.khepri.feature.friends.ui.components.NoteRow
import com.fernandocorreia.khepri.feature.friends.ui.components.WorkoutRow

/** All of somebody's workouts, newest first, twenty at a time. */
@Composable
fun ProfileWorkoutsScreen(viewModel: ProfileWorkoutsViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ProfileWorkoutsContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun ProfileWorkoutsContent(
    state: ProfileWorkoutsUiState,
    onEvent: (ProfileWorkoutsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.testTag("profile-workouts"),
        containerColor = KhepriTheme.colors.background,
        contentColor = KhepriTheme.colors.foreground,
        topBar = { SectionTopBar(stringResource(R.string.workouts), { onEvent(ProfileWorkoutsEvent.Back) }) },
    ) { padding ->
        PageFrame(
            state.page,
            { onEvent(ProfileWorkoutsEvent.Refresh) },
            "profile-workouts",
            Modifier.padding(padding),
            stringResource(R.string.workouts_did_not_load),
        ) {
            WorkoutList(it, state, onEvent)
        }
    }
}

@Composable
private fun WorkoutList(page: WorkoutPage, state: ProfileWorkoutsUiState, onEvent: (ProfileWorkoutsEvent) -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize().testTag("profile-workouts-list"),
        contentPadding =
            PaddingValues(
                start = KhepriTheme.spacing.lg,
                top = KhepriTheme.spacing.sm,
                end = KhepriTheme.spacing.lg,
                bottom = KhepriTheme.spacing.xxl,
            ),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        state.page.stale?.let { item(key = "stale") { StalenessLine(it) } }
        if (page.cards.isEmpty()) {
            item(key = "none") {
                val note = if (page.shared) R.string.no_workouts_yet else R.string.workouts_arent_shared
                NoteRow(stringResource(note), Modifier.clip(groupedShape(0, 0)))
            }
        }
        itemsIndexed(page.cards, key = { _, card -> card.id }) { index, card ->
            WorkoutRow(
                card,
                state.zone,
                onClick = { onEvent(ProfileWorkoutsEvent.Open(card)) },
                modifier = Modifier.clip(groupedShape(index, page.cards.lastIndex)),
            )
        }
        if (page.before != null) item(key = "more") { More(state, onEvent) }
    }
}

@Composable
private fun More(state: ProfileWorkoutsUiState, onEvent: (ProfileWorkoutsEvent) -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        state.moreError?.let { ErrorLine(it, "more-error", Modifier.padding(top = KhepriTheme.spacing.sm)) }
        TextButton(
            onClick = { onEvent(ProfileWorkoutsEvent.More) },
            enabled = !state.loadingMore,
            modifier = Modifier.testTag("more-workouts"),
        ) {
            Text(stringResource(R.string.more))
        }
    }
}

@Preview
@Composable
private fun ProfileWorkoutsPreview() {
    KhepriTheme { ProfileWorkoutsContent(previewWorkouts, onEvent = {}) }
}
