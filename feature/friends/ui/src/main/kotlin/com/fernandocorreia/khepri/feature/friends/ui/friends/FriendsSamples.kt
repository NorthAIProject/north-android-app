package com.fernandocorreia.khepri.feature.friends.ui.friends

import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.friends.domain.model.FeedItem
import com.fernandocorreia.khepri.feature.friends.domain.model.Person
import com.fernandocorreia.khepri.feature.friends.domain.model.Sharing
import com.fernandocorreia.khepri.feature.friends.domain.model.SocialOverview
import com.fernandocorreia.khepri.feature.friends.ui.awards.previewFirstWorkout
import com.fernandocorreia.khepri.feature.friends.ui.awards.previewHundred
import com.fernandocorreia.khepri.feature.friends.ui.awards.previewMedal
import com.fernandocorreia.khepri.feature.friends.ui.awards.previewStreak
import com.fernandocorreia.khepri.feature.friends.ui.components.previewAna
import com.fernandocorreia.khepri.feature.friends.ui.components.previewBo
import com.fernandocorreia.khepri.feature.friends.ui.components.previewPushDay
import java.time.Instant

/** Shared by previews and tests. */
internal val previewNow: Instant = Instant.parse("2026-10-20T20:30:00Z")

internal val previewFeed =
    listOf(
        FeedItem(
            id = "f1",
            author = previewAna,
            mine = false,
            title = "Finished Push day",
            detail = "60 min",
            at = Instant.parse("2026-10-20T18:30:00Z"),
            isRecap = false,
            kudos = 3,
            kudoed = true,
            workout = previewPushDay,
            awards = emptyList(),
        ),
        FeedItem(
            id = "f2",
            author = Person("me", "Sam", "sam_lifts"),
            mine = true,
            title = "7 days in a row",
            detail = "Checked in every day this week",
            at = Instant.parse("2026-10-19T08:00:00Z"),
            isRecap = false,
            kudos = 2,
            kudoed = false,
            workout = null,
            awards = emptyList(),
        ),
        FeedItem(
            id = "f3",
            author = previewBo,
            mine = false,
            title = "Shared their week",
            detail = "4 workouts, 5 check-ins",
            at = Instant.parse("2026-10-13T08:00:00Z"),
            isRecap = true,
            kudos = 0,
            kudoed = false,
            workout = null,
            awards = emptyList(),
        ),
        FeedItem(
            id = "f4",
            author = previewAna,
            mine = false,
            title = "Earned 4 badges",
            detail = "30-Day Streak and 3 more",
            at = Instant.parse("2026-10-12T08:00:00Z"),
            isRecap = false,
            kudos = 1,
            kudoed = false,
            workout = null,
            awards =
                listOf(previewStreak, previewFirstWorkout, previewMedal, previewHundred.copy(earnedAt = previewNow)),
        ),
    )

internal val previewOverview =
    SocialOverview(
        handle = "sam_lifts",
        inviteUrl = "https://kheprios.com/i/k7m2p9qx4r",
        joined = 2,
        following = listOf(previewAna, previewBo),
        followers = listOf(previewAna),
        blocked = listOf(Person("c", "Carl Q", "carl")),
    )

internal val previewSharing = Sharing(training = true, streaks = false, goals = true, xp = true, awards = true)

internal val previewFriends =
    FriendsUiState(
        page = PageState(Loadable.Content(FriendsPage(previewOverview, previewFeed, feedError = null, previewSharing))),
        now = previewNow,
    )
