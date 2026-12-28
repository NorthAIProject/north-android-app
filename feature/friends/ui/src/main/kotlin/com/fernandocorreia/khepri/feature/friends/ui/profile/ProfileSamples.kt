package com.fernandocorreia.khepri.feature.friends.ui.profile

import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.friends.domain.model.Level
import com.fernandocorreia.khepri.feature.friends.domain.model.Profile
import com.fernandocorreia.khepri.feature.friends.domain.model.SharedAwards
import com.fernandocorreia.khepri.feature.friends.domain.model.SharedWorkouts
import com.fernandocorreia.khepri.feature.friends.ui.awards.previewAwards
import com.fernandocorreia.khepri.feature.friends.ui.awards.previewChallenge
import com.fernandocorreia.khepri.feature.friends.ui.components.previewPushDay
import com.fernandocorreia.khepri.feature.friends.ui.components.previewRun
import java.time.ZoneOffset

/** Shared by previews and tests. */
internal val previewProfile =
    Profile(
        id = "a",
        name = "Ana Maria Reis",
        handle = "ana_runs",
        followers = 1204,
        following = 9,
        isSelf = false,
        isFollowing = false,
        level = Level(3, "Regular", floor = 300, next = 800),
        workoutCount = 14,
        workouts = SharedWorkouts.Recent(listOf(previewPushDay, previewRun)),
        awards = SharedAwards.Held(previewAwards.earned),
        challenge = previewChallenge,
    )

internal fun Profile.shown() = ProfileUiState(handle, ZoneOffset.UTC, PageState(Loadable.Content(this)))
