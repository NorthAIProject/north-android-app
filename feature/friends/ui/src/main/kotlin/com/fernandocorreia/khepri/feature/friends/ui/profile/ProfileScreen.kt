package com.fernandocorreia.khepri.feature.friends.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionPage
import com.fernandocorreia.khepri.core.ui.wholeNumber
import com.fernandocorreia.khepri.feature.friends.domain.model.Profile
import com.fernandocorreia.khepri.feature.friends.domain.model.SharedAwards
import com.fernandocorreia.khepri.feature.friends.domain.model.SharedWorkouts
import com.fernandocorreia.khepri.feature.friends.domain.usecase.Follow
import com.fernandocorreia.khepri.feature.friends.ui.awards.AwardDetailSheet
import com.fernandocorreia.khepri.feature.friends.ui.awards.ChallengeRow
import com.fernandocorreia.khepri.feature.friends.ui.awards.CoinStrip
import com.fernandocorreia.khepri.feature.friends.ui.components.Initials
import com.fernandocorreia.khepri.feature.friends.ui.components.NoteRow
import com.fernandocorreia.khepri.feature.friends.ui.components.WorkoutRow
import com.fernandocorreia.khepri.feature.friends.ui.components.atHandle
import java.time.ZoneId

/** Somebody's profile, or your own as others see it: as much as they share with you. */
@Composable
fun ProfileScreen(viewModel: ProfileViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ProfileContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun ProfileContent(state: ProfileUiState, onEvent: (ProfileEvent) -> Unit, modifier: Modifier = Modifier) {
    SectionPage(
        atHandle(state.handle),
        state.page,
        onBack = { onEvent(ProfileEvent.Back) },
        onRefresh = { onEvent(ProfileEvent.Refresh) },
        tag = "profile",
        modifier = modifier,
        failedTitle = stringResource(R.string.profile_did_not_load),
    ) { profile ->
        GroupedSection {
            GroupedRow(merged = false) {
                ProfileHeader(profile, state, onFollow = { onEvent(ProfileEvent.Follow(profile)) })
            }
        }
        profile.challenge?.let { GroupedSection(header = stringResource(R.string.this_month)) { ChallengeRow(it) } }
        AwardsSection(profile, onEvent)
        WorkoutsSection(profile, state.zone, onEvent)
    }
    AwardDetailSheet(state.opened, state.zone, onClose = { onEvent(ProfileEvent.CloseAward) })
}

@Composable
private fun RowScope.ProfileHeader(profile: Profile, state: ProfileUiState, onFollow: () -> Unit) {
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
        Row(
            Modifier.semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Initials(profile.name, size = 56.dp)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(profile.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
                Text(
                    atHandle(profile.handle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = KhepriTheme.colors.mutedForeground,
                )
                profile.level?.let {
                    Text(
                        stringResource(R.string.level_x_x, it.number, it.title),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs),
        ) {
            profile.workoutCount?.let { Count(it, stringResource(R.string.workouts)) }
            Count(profile.followers, stringResource(R.string.followers))
            Count(profile.following, stringResource(R.string.following))
        }
        if (!profile.isSelf) FollowButton(profile.isFollowing, state.sending, onFollow)
        state.error?.let { ErrorLine(it, "profile-error") }
    }
}

@Composable
private fun Count(count: Int, label: String) {
    Row(
        Modifier.semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs),
    ) {
        Text(wholeNumber(count.toDouble()), style = MaterialTheme.typography.bodyMedium)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = KhepriTheme.colors.mutedForeground)
    }
}

/** Following is what the page is for, so it is the loud one; leaving is quiet. */
@Composable
private fun FollowButton(isFollowing: Boolean, sending: Boolean, onClick: () -> Unit) {
    val tagged = Modifier.testTag("profile-follow")
    if (isFollowing) {
        OutlinedButton(onClick, tagged.fillMaxWidth().heightIn(min = 50.dp), enabled = !sending) {
            Text(stringResource(R.string.unfollow))
        }
    } else {
        ProminentButton(stringResource(R.string.follow), onClick, tagged, loading = sending)
    }
}

@Composable
private fun AwardsSection(profile: Profile, onEvent: (ProfileEvent) -> Unit) {
    GroupedSection(header = stringResource(R.string.awards)) {
        when (val awards = profile.awards) {
            SharedAwards.Hidden -> NoteRow(stringResource(R.string.awards_arent_shared))
            SharedAwards.None -> NoteRow(stringResource(R.string.no_awards_yet))
            is SharedAwards.Held -> CoinStrip(awards.newest, onOpen = { onEvent(ProfileEvent.OpenAward(it)) })
        }
        if (profile.awardsLink != null) {
            NavigationRow(
                stringResource(R.string.see_all_2),
                { onEvent(ProfileEvent.AllAwards(profile)) },
                Modifier.testTag("profile-all-awards"),
            )
        }
    }
}

@Composable
private fun WorkoutsSection(profile: Profile, zone: ZoneId, onEvent: (ProfileEvent) -> Unit) {
    GroupedSection(header = stringResource(R.string.workouts)) {
        when (val workouts = profile.workouts) {
            SharedWorkouts.Hidden -> NoteRow(stringResource(R.string.workouts_arent_shared))
            SharedWorkouts.None -> NoteRow(stringResource(R.string.no_workouts_yet))
            is SharedWorkouts.Recent -> {
                workouts.cards.forEach { card ->
                    WorkoutRow(card, zone, onClick = { onEvent(ProfileEvent.Workout(profile, card)) })
                }
                NavigationRow(
                    stringResource(R.string.see_all_2),
                    { onEvent(ProfileEvent.AllWorkouts(profile)) },
                    Modifier.testTag("profile-all-workouts"),
                )
            }
        }
    }
}

@Preview
@Composable
private fun ProfilePreview() {
    KhepriTheme { ProfileContent(previewProfile.shown(), onEvent = {}) }
}
