package com.fernandocorreia.khepri.feature.friends.ui.awards

import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.friends.domain.model.Award
import com.fernandocorreia.khepri.feature.friends.domain.model.Awards
import com.fernandocorreia.khepri.feature.friends.domain.model.AwardsPage
import com.fernandocorreia.khepri.feature.friends.domain.model.MonthlyChallenge
import com.fernandocorreia.khepri.feature.friends.domain.model.MonthlyMedal
import com.fernandocorreia.khepri.feature.friends.domain.model.PersonAwards
import java.time.Instant
import java.time.ZoneOffset

/** Shared by previews and tests. */
internal val previewFirstWorkout =
    Award(
        id = "workouts_1",
        area = "training",
        name = "First Workout",
        description = "Finish your first workout.",
        target = 1,
        earnedAt = Instant.parse("2026-10-20T01:30:00Z"),
        rarity = "38%",
    )

internal val previewStreak =
    Award(
        id = "streak_30",
        area = "consistency",
        name = "30-Day Streak",
        description = "Stay active 30 days in a row.",
        target = 30,
        earnedAt = Instant.parse("2026-09-02T08:00:00Z"),
        rarity = "<1%",
    )

internal val previewMedal =
    Award(
        id = "monthly-2026-09",
        area = "monthly",
        name = "September Challenge",
        description = "Finish 12 workouts in September.",
        target = 12,
        earnedAt = Instant.parse("2026-09-28T18:00:00Z"),
        monthly = MonthlyMedal("2026-09", 12),
    )

internal val previewHundred =
    Award(
        id = "workouts_100",
        area = "training",
        name = "100 Workouts",
        description = "Finish 100 workouts.",
        target = 100,
        progress = 72,
    )

private val previewWater =
    Award(
        id = "water_30",
        area = "hydration",
        name = "Well Watered",
        description = "Reach your water goal on 30 days.",
        target = 30,
        progress = 4,
    )

internal val previewChallenge =
    MonthlyChallenge(
        month = "2026-10",
        target = 12,
        progress = 8,
        met = false,
        title = "October Challenge",
        goal = "Finish 12 workouts in October.",
        progressText = "8 of 12 workouts",
    )

internal val previewAwards =
    Awards(
        earned = listOf(previewStreak, previewMedal, previewFirstWorkout),
        locked = listOf(previewWater, previewHundred),
        challenge = previewChallenge,
        handle = "sam_lifts",
    )

internal val previewPersonAwards =
    PersonAwards("Ana Maria Reis", shared = true, earned = listOf(previewStreak, previewMedal, previewFirstWorkout))

internal fun Awards.shown(unseen: Set<String> = emptySet()) =
    AwardsUiState(ZoneOffset.UTC, PageState(Loadable.Content(AwardsPage(this, unseen))))

internal fun PersonAwards.shown() = PersonAwardsUiState(name, ZoneOffset.UTC, PageState(Loadable.Content(this)))
