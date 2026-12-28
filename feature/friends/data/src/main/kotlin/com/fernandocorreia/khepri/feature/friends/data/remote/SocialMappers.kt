package com.fernandocorreia.khepri.feature.friends.data.remote

import com.fernandocorreia.khepri.core.api.model.ConnectionViewDto
import com.fernandocorreia.khepri.core.api.model.FeedItemDto
import com.fernandocorreia.khepri.core.api.model.PersonViewDto
import com.fernandocorreia.khepri.core.api.model.SharingDto
import com.fernandocorreia.khepri.core.api.model.SocialOverviewDto
import com.fernandocorreia.khepri.feature.friends.domain.model.FeedItem
import com.fernandocorreia.khepri.feature.friends.domain.model.Person
import com.fernandocorreia.khepri.feature.friends.domain.model.Sharing
import com.fernandocorreia.khepri.feature.friends.domain.model.SocialOverview

/** The server sends an empty handle for somebody who never chose one. */
internal fun person(id: String, name: String, handle: String) = Person(id, name, handle.ifEmpty { null })

internal fun SocialOverviewDto.toOverview() =
    SocialOverview(
        handle = handle,
        inviteUrl = invite.url,
        joined = joined,
        following = following.map { it.toPerson() },
        followers = followers.map { it.toPerson() },
        blocked = blocked.map { it.toPerson() },
    )

private fun ConnectionViewDto.toPerson() = person(id, displayName, handle)

private fun PersonViewDto.toPerson() = person(id, displayName, handle)

internal fun SharingDto.toSharing() = Sharing(training, streaks, goals, xp, awards)

/** A null `xp` or `awards` is left out of the body. */
internal fun Sharing.toDto() = SharingDto(training, streaks, goals, xp, awards)

internal fun FeedItemDto.toItem() =
    FeedItem(
        id = id,
        author = person(userId, displayName, handle),
        mine = mine,
        title = title,
        detail = detail,
        at = occurredAt,
        isRecap = kind == "recap_shared",
        kudos = kudos,
        kudoed = kudoed,
        workout = workout?.toCard(),
        awards = toAwards(),
    )
