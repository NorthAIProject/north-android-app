package com.fernandocorreia.khepri.feature.friends.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.AchievementsApi
import com.fernandocorreia.khepri.core.api.endpoint.BlocksApi
import com.fernandocorreia.khepri.core.api.endpoint.FeedApi
import com.fernandocorreia.khepri.core.api.endpoint.FollowersApi
import com.fernandocorreia.khepri.core.api.endpoint.FollowsApi
import com.fernandocorreia.khepri.core.api.endpoint.InvitesApi
import com.fernandocorreia.khepri.core.api.endpoint.SocialApi
import com.fernandocorreia.khepri.core.api.model.FollowRequestDto
import com.fernandocorreia.khepri.core.api.model.SetHandleRequestDto
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.core.network.apiCallUnit
import com.fernandocorreia.khepri.feature.friends.data.remote.toDto
import com.fernandocorreia.khepri.feature.friends.data.remote.toItem
import com.fernandocorreia.khepri.feature.friends.data.remote.toOverview
import com.fernandocorreia.khepri.feature.friends.data.remote.toSharing
import com.fernandocorreia.khepri.feature.friends.domain.model.ConnectionChange
import com.fernandocorreia.khepri.feature.friends.domain.model.FeedItem
import com.fernandocorreia.khepri.feature.friends.domain.model.Sharing
import com.fernandocorreia.khepri.feature.friends.domain.model.SocialOverview
import com.fernandocorreia.khepri.feature.friends.domain.repository.SocialRepository
import javax.inject.Inject

/** Who is connected with whom. */
internal class ConnectionCalls
@Inject
constructor(private val follows: FollowsApi, private val followers: FollowersApi, private val blocks: BlocksApi) {
    suspend fun follow(handle: String): Outcome<Unit> = apiCall(map = {}) { follows.follow(FollowRequestDto(handle)) }

    suspend fun change(id: String, change: ConnectionChange): Outcome<Unit> = apiCallUnit {
        when (change) {
            ConnectionChange.Unfollow -> follows.unfollow(id)
            ConnectionChange.RemoveFollower -> followers.removeFollower(id)
            ConnectionChange.Block -> blocks.block(id)
            ConnectionChange.Unblock -> blocks.unblock(id)
        }
    }
}

/** iOS `FriendsService`. */
internal class SocialRepositoryImpl
@Inject
constructor(
    private val social: SocialApi,
    private val connections: ConnectionCalls,
    private val invites: InvitesApi,
    private val feed: FeedApi,
    private val achievements: AchievementsApi,
    private val seen: SeenCards,
) : SocialRepository {
    override suspend fun overview(): Outcome<SocialOverview> = apiCall(map = { it.toOverview() }) { social.getSocial() }

    override suspend fun setHandle(handle: String): Outcome<String> =
        apiCall(map = { it.handle }) { social.setHandle(SetHandleRequestDto(handle)) }

    override suspend fun follow(handle: String): Outcome<Unit> = connections.follow(handle)

    override suspend fun change(personId: String, change: ConnectionChange): Outcome<Unit> =
        connections.change(personId, change)

    override suspend fun redeem(code: String): Outcome<Boolean> =
        apiCall(map = { it.redeemed }) { invites.redeemInvite(code) }

    override suspend fun sharing(): Outcome<Sharing> = apiCall(map = { it.toSharing() }) { social.getSharing() }

    override suspend fun setSharing(sharing: Sharing): Outcome<Unit> =
        apiCall(map = {}) { social.setSharing(sharing.toDto()) }

    override suspend fun feed(): Outcome<List<FeedItem>> {
        val account = seen.account()
        return apiCall(map = { page -> page.items.map { it.toItem() } }) { feed.getFeed() }
            .also { if (it is Outcome.Ok) seen.keep(account, it.value.mapNotNull(FeedItem::workout)) }
    }

    override suspend fun kudos(id: String, given: Boolean): Outcome<Unit> = apiCallUnit {
        if (given) achievements.giveKudos(id) else achievements.takeKudos(id)
    }
}
