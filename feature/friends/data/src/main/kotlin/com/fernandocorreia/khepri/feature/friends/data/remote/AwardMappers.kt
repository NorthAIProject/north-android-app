package com.fernandocorreia.khepri.feature.friends.data.remote

import com.fernandocorreia.khepri.core.api.model.AwardViewDto
import com.fernandocorreia.khepri.core.api.model.AwardsDto
import com.fernandocorreia.khepri.core.api.model.FeedItemDto
import com.fernandocorreia.khepri.core.api.model.MonthlyChallengeViewDto
import com.fernandocorreia.khepri.core.api.model.MonthlyMedalViewDto
import com.fernandocorreia.khepri.core.api.model.PersonAwardsDto
import com.fernandocorreia.khepri.core.api.model.ProfileViewDto
import com.fernandocorreia.khepri.feature.friends.domain.model.Award
import com.fernandocorreia.khepri.feature.friends.domain.model.Awards
import com.fernandocorreia.khepri.feature.friends.domain.model.MonthlyChallenge
import com.fernandocorreia.khepri.feature.friends.domain.model.MonthlyMedal
import com.fernandocorreia.khepri.feature.friends.domain.model.PersonAwards
import com.fernandocorreia.khepri.feature.friends.domain.model.SharedAwards

internal fun AwardViewDto.toAward() =
    Award(
        id = id,
        area = area,
        name = name,
        description = description,
        target = target,
        earnedAt = earnedAt,
        progress = progress ?: 0,
        rarity = rarity?.ifEmpty { null },
        monthly = monthly?.toMedal(),
    )

private fun MonthlyMedalViewDto.toMedal() = MonthlyMedal(month, target)

private fun MonthlyChallengeViewDto.toChallenge() =
    MonthlyChallenge(month, target, progress, met, title, goal, progressText)

internal fun AwardsDto.toAwards() =
    Awards(
        earned = earned.map { it.toAward() },
        locked = locked.map { it.toAward() },
        challenge = monthlyChallenge?.toChallenge(),
        handle = handle?.ifEmpty { null },
    )

internal fun PersonAwardsDto.toPersonAwards() = PersonAwards(displayName, shared, earned.map { it.toAward() })

/** The server leaves `awards` out when there are none yet. */
internal fun ProfileViewDto.sharedAwards(): SharedAwards =
    when {
        shares?.awards != true -> SharedAwards.Hidden
        awards.isNullOrEmpty() -> SharedAwards.None
        else -> SharedAwards.Held(awards.orEmpty().map { it.toAward() })
    }

/** Shared as awards are; your own always shows. */
internal fun ProfileViewDto.sharedChallenge(): MonthlyChallenge? =
    monthlyChallenge?.takeIf { relationship.self || shares?.awards == true }?.toChallenge()

/** Every badge of a badge moment, or the medal a monthly one stands for. */
internal fun FeedItemDto.toAwards(): List<Award> =
    when (kind) {
        "badge_earned" -> badges.orEmpty().map { it.toAward() }
        "monthly_challenge_met" -> listOfNotNull(monthly?.let { medalOf(it) })
        else -> emptyList()
    }

private fun FeedItemDto.medalOf(monthly: MonthlyMedalViewDto) =
    Award(
        id = "monthly-${monthly.month}",
        area = "monthly",
        name = title,
        description = detail,
        target = monthly.target,
        earnedAt = occurredAt,
        monthly = monthly.toMedal(),
    )
