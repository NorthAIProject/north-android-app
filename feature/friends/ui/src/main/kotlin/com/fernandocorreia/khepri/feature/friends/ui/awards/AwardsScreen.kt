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
import com.fernandocorreia.khepri.core.ui.groupedText
import com.fernandocorreia.khepri.feature.friends.ui.components.NoteRow

/**
 * Your badges: the ones you have earned, and how far along the rest are. Badges are for the doing; they carry no XP.
 */
@Composable
fun AwardsScreen(viewModel: AwardsViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AwardsContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun AwardsContent(state: AwardsUiState, onEvent: (AwardsEvent) -> Unit, modifier: Modifier = Modifier) {
    SectionPage(
        stringResource(R.string.awards),
        state.page,
        onBack = { onEvent(AwardsEvent.Back) },
        onRefresh = { onEvent(AwardsEvent.Refresh) },
        tag = "awards",
        modifier = modifier,
        failedTitle = stringResource(R.string.awards_did_not_load),
    ) { page ->
        val awards = page.awards
        awards.challenge?.let { GroupedSection(header = stringResource(R.string.this_month)) { ChallengeRow(it) } }
        GroupedSection(header = groupedText(R.string.earned_x_of_x, awards.badgesEarned, awards.badges)) {
            if (awards.earned.isEmpty()) NoteRow(stringResource(R.string.finish_a_workout_check_in_or_hit_a_goal))
            awards.newest.forEach { award ->
                AwardRow(award, onClick = { onEvent(AwardsEvent.Open(award)) }, isNew = page.isNew(award))
            }
        }
        if (awards.locked.isNotEmpty()) {
            GroupedSection(header = stringResource(R.string.still_to_earn)) {
                awards.nearest.forEach { AwardRow(it, onClick = { onEvent(AwardsEvent.Open(it)) }) }
            }
        }
    }
    AwardDetailSheet(state.opened, state.zone, onClose = { onEvent(AwardsEvent.CloseAward) })
}

@Preview
@Composable
private fun AwardsPreview() {
    KhepriTheme { AwardsContent(previewAwards.shown(), onEvent = {}) }
}
