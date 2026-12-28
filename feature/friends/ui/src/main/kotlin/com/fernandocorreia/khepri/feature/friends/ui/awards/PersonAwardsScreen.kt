package com.fernandocorreia.khepri.feature.friends.ui.awards

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionPage
import com.fernandocorreia.khepri.feature.friends.ui.components.NoteRow

/** Everything somebody has earned, if they share it. */
@Composable
fun PersonAwardsScreen(viewModel: PersonAwardsViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    PersonAwardsContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun PersonAwardsContent(
    state: PersonAwardsUiState,
    onEvent: (PersonAwardsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    SectionPage(
        stringResource(R.string.x_s_awards, state.name),
        state.page,
        onBack = { onEvent(PersonAwardsEvent.Back) },
        onRefresh = { onEvent(PersonAwardsEvent.Refresh) },
        tag = "person-awards",
        modifier = modifier,
        failedTitle = stringResource(R.string.awards_did_not_load),
    ) { person ->
        GroupedSection {
            when {
                !person.shared -> NoteRow(stringResource(R.string.awards_arent_shared))
                person.earned.isEmpty() -> NoteRow(stringResource(R.string.no_awards_yet))
                else -> person.newest.forEach { AwardRow(it, onClick = { onEvent(PersonAwardsEvent.Open(it)) }) }
            }
        }
    }
    AwardDetailSheet(state.opened, state.zone, onClose = { onEvent(PersonAwardsEvent.CloseAward) })
}

@Preview
@Composable
private fun PersonAwardsPreview() {
    KhepriTheme { PersonAwardsContent(previewPersonAwards.shown(), onEvent = {}) }
}
