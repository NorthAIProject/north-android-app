package com.fernandocorreia.khepri.feature.friends.ui.friends

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.ScreenAsk
import com.fernandocorreia.khepri.core.navigation.ui.ConsumeAsks
import com.fernandocorreia.khepri.core.ui.CollectEffects
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.PageFrame
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionTopBar
import com.fernandocorreia.khepri.core.ui.StalenessLine
import com.fernandocorreia.khepri.core.ui.groupedShape
import com.fernandocorreia.khepri.feature.friends.domain.model.ConnectionChange
import com.fernandocorreia.khepri.feature.friends.domain.model.FeedItem
import com.fernandocorreia.khepri.feature.friends.domain.model.Leaderboard
import com.fernandocorreia.khepri.feature.friends.domain.model.Person
import com.fernandocorreia.khepri.feature.friends.domain.model.Profile
import com.fernandocorreia.khepri.feature.friends.domain.usecase.RedeemInvite
import com.fernandocorreia.khepri.feature.friends.ui.R as FriendsR
import com.fernandocorreia.khepri.feature.friends.ui.awards.AwardDetailSheet

/** What friends shared, how they find you, what they see, and who they are. */
@Composable
fun FriendsScreen(viewModel: FriendsViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ConsumeAsks(pick = { it as? ScreenAsk.RedeemInvite }) { viewModel.onEvent(FriendsEvent.RedeemInvite) }
    val list = rememberLazyListState()
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            FriendsEffect.Connected -> list.animateScrollToItem(0)
        }
    }
    FriendsContent(state, viewModel::onEvent, modifier, list)
}

@Composable
internal fun FriendsContent(
    state: FriendsUiState,
    onEvent: (FriendsEvent) -> Unit,
    modifier: Modifier = Modifier,
    list: LazyListState = rememberLazyListState(),
) {
    Scaffold(
        modifier = modifier.testTag("friends"),
        containerColor = KhepriTheme.colors.background,
        contentColor = KhepriTheme.colors.foreground,
        topBar = { SectionTopBar(stringResource(R.string.friends), { onEvent(FriendsEvent.Back) }) },
    ) { padding ->
        PageFrame(
            state.page,
            { onEvent(FriendsEvent.Refresh) },
            "friends",
            Modifier.padding(padding).consumeWindowInsets(padding).imePadding(),
            stringResource(R.string.friends_did_not_load),
        ) { page ->
            FriendsList(page, state, onEvent, list)
        }
    }
    AwardDetailSheet(state.opened, state.zone, onClose = { onEvent(FriendsEvent.CloseAward) })
}

@Composable
private fun FriendsList(
    page: FriendsPage,
    state: FriendsUiState,
    onEvent: (FriendsEvent) -> Unit,
    list: LazyListState,
) {
    val overview = page.overview
    LazyColumn(
        Modifier.fillMaxSize().testTag("friends-list"),
        state = list,
        contentPadding =
            PaddingValues(
                start = KhepriTheme.spacing.lg,
                top = KhepriTheme.spacing.sm,
                end = KhepriTheme.spacing.lg,
                bottom = KhepriTheme.spacing.xxl,
            ),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        // One item: a line put in above the first row on screen would stay out of sight.
        item(key = "top") {
            Column {
                state.page.stale?.let { StalenessLine(it) }
                if (state.connected) ConnectedLine()
                Links(overview.handle, onEvent)
            }
        }
        feed(page, state, onEvent)
        spaced("invite") { InviteSection(overview, it) }
        spaced("handle") { HandleSection(overview.handle, state.handle, onEvent, it) }
        page.sharing?.let { sharing -> spaced("sharing") { SharingSection(sharing, state.sharingError, onEvent, it) } }
        spaced("follow") { FollowSection(state.follow, onEvent, it) }
        section("following", R.string.following, R.string.nobody_yet, overview.following, Person::id) {
            ConnectionRow(it, ConnectionChange.Unfollow, it.id in state.changing, state.refused[it.id], onEvent)
        }
        section("followers", R.string.followers, R.string.nobody_follows_you_yet, overview.followers, Person::id) {
            ConnectionRow(it, ConnectionChange.RemoveFollower, it.id in state.changing, state.refused[it.id], onEvent)
        }
        if (overview.blocked.isNotEmpty()) {
            section("blocked", R.string.blocked, R.string.nobody_yet, overview.blocked, Person::id) {
                BlockedRow(it, it.id in state.changing, state.refused[it.id], onEvent)
            }
        }
    }
}

/** A feed that has never been read says why, not that there is nothing in it. */
private fun LazyListScope.feed(page: FriendsPage, state: FriendsUiState, onEvent: (FriendsEvent) -> Unit) {
    val feed = page.feed
    if (feed != null) {
        section("recent", R.string.recent, R.string.nothing_yet_finish_a_workout_keep_a, feed, FeedItem::id) {
            FeedRow(it, state.now, state.refused[it.id], onEvent)
        }
    } else {
        item(key = "recent-title") { SectionTitle(stringResource(R.string.recent)) }
        page.feedError?.let { error ->
            item(key = "recent-failed") {
                ControlRow(Modifier.clip(groupedShape(0, 0))) {
                    ErrorLine(error, "feed-failed", onRetry = { onEvent(FriendsEvent.Refresh) })
                }
            }
        }
    }
}

private fun LazyListScope.spaced(key: String, content: @Composable (Modifier) -> Unit) {
    item(key = key) { content(Modifier.padding(top = KhepriTheme.spacing.lg)) }
}

@Composable
private fun Links(handle: String, onEvent: (FriendsEvent) -> Unit) {
    GroupedSection {
        if (handle.isNotEmpty()) {
            NavigationRow(
                stringResource(R.string.your_profile),
                { onEvent(FriendsEvent.Profile(handle)) },
                Modifier.testTag("your-profile"),
                icon = painterResource(FriendsR.drawable.ic_account),
            )
        }
        NavigationRow(
            stringResource(R.string.leaderboard),
            { onEvent(FriendsEvent.Leaderboard) },
            Modifier.testTag("open-leaderboard"),
            icon = painterResource(FriendsR.drawable.ic_leaderboard),
        )
    }
}

@Composable
private fun ConnectedLine() {
    Row(
        Modifier.fillMaxWidth()
            .padding(horizontal = KhepriTheme.spacing.lg, vertical = KhepriTheme.spacing.sm)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .testTag("friends-connected"),
        horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val signal = KhepriTheme.colors.signal
        Icon(painterResource(FriendsR.drawable.ic_friends), contentDescription = null, tint = signal)
        Text(
            stringResource(R.string.youre_connected_with_the_friend_who),
            style = MaterialTheme.typography.bodyMedium,
            color = signal,
        )
    }
}

@Preview
@Composable
private fun FriendsPreview() {
    KhepriTheme { FriendsContent(previewFriends, onEvent = {}) }
}
