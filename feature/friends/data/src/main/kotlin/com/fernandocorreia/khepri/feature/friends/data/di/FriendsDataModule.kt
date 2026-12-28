package com.fernandocorreia.khepri.feature.friends.data.di

import com.fernandocorreia.khepri.core.api.endpoint.AchievementsApi
import com.fernandocorreia.khepri.core.api.endpoint.AwardsApi
import com.fernandocorreia.khepri.core.api.endpoint.BlocksApi
import com.fernandocorreia.khepri.core.api.endpoint.FeedApi
import com.fernandocorreia.khepri.core.api.endpoint.FollowersApi
import com.fernandocorreia.khepri.core.api.endpoint.FollowsApi
import com.fernandocorreia.khepri.core.api.endpoint.InvitesApi
import com.fernandocorreia.khepri.core.api.endpoint.LeaderboardApi
import com.fernandocorreia.khepri.core.api.endpoint.ProfilesApi
import com.fernandocorreia.khepri.core.api.endpoint.SocialApi
import com.fernandocorreia.khepri.core.api.endpoint.XpApi
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.network.di.ApiServices
import com.fernandocorreia.khepri.feature.friends.data.repository.AwardsRepositoryImpl
import com.fernandocorreia.khepri.feature.friends.data.repository.LeaderboardRepositoryImpl
import com.fernandocorreia.khepri.feature.friends.data.repository.ProfileRepositoryImpl
import com.fernandocorreia.khepri.feature.friends.data.repository.SeenCards
import com.fernandocorreia.khepri.feature.friends.data.repository.SocialRepositoryImpl
import com.fernandocorreia.khepri.feature.friends.domain.AwardsCenter
import com.fernandocorreia.khepri.feature.friends.domain.repository.AwardsRepository
import com.fernandocorreia.khepri.feature.friends.domain.repository.LeaderboardRepository
import com.fernandocorreia.khepri.feature.friends.domain.repository.ProfileRepository
import com.fernandocorreia.khepri.feature.friends.domain.repository.SocialRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

@Module
@InstallIn(SingletonComponent::class)
internal abstract class FriendsDataModule {
    @Binds internal abstract fun social(impl: SocialRepositoryImpl): SocialRepository

    @Binds internal abstract fun leaderboard(impl: LeaderboardRepositoryImpl): LeaderboardRepository

    @Binds internal abstract fun profiles(impl: ProfileRepositoryImpl): ProfileRepository

    @Binds internal abstract fun awards(impl: AwardsRepositoryImpl): AwardsRepository

    @Binds @IntoSet internal abstract fun seenCards(cards: SeenCards): SignOutCleaner

    @Binds @IntoSet internal abstract fun awardsCenter(center: AwardsCenter): SignOutCleaner

    internal companion object {
        @Provides internal fun socialApi(services: ApiServices): SocialApi = services.create()

        @Provides internal fun followsApi(services: ApiServices): FollowsApi = services.create()

        @Provides internal fun followersApi(services: ApiServices): FollowersApi = services.create()

        @Provides internal fun blocksApi(services: ApiServices): BlocksApi = services.create()

        @Provides internal fun invitesApi(services: ApiServices): InvitesApi = services.create()

        @Provides internal fun feedApi(services: ApiServices): FeedApi = services.create()

        @Provides internal fun achievementsApi(services: ApiServices): AchievementsApi = services.create()
    }
}

/** What the leaderboard, the profiles and the awards call. */
@Module
@InstallIn(SingletonComponent::class)
internal object PeopleApiModule {
    @Provides internal fun leaderboardApi(services: ApiServices): LeaderboardApi = services.create()

    @Provides internal fun xpApi(services: ApiServices): XpApi = services.create()

    @Provides internal fun profilesApi(services: ApiServices): ProfilesApi = services.create()

    @Provides internal fun awardsApi(services: ApiServices): AwardsApi = services.create()
}
