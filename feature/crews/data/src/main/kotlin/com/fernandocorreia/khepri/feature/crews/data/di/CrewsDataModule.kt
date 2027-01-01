package com.fernandocorreia.khepri.feature.crews.data.di

import com.fernandocorreia.khepri.core.api.endpoint.CrewsApi
import com.fernandocorreia.khepri.core.api.endpoint.ModerationApi
import com.fernandocorreia.khepri.core.common.CrewUnread
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.network.di.ApiServices
import com.fernandocorreia.khepri.feature.crews.data.repository.CrewMessagesRepositoryImpl
import com.fernandocorreia.khepri.feature.crews.data.repository.CrewPages
import com.fernandocorreia.khepri.feature.crews.data.repository.CrewSpaceRepositoryImpl
import com.fernandocorreia.khepri.feature.crews.data.repository.CrewUnreadCounts
import com.fernandocorreia.khepri.feature.crews.data.repository.CrewsRepositoryImpl
import com.fernandocorreia.khepri.feature.crews.domain.CrewOutbox
import com.fernandocorreia.khepri.feature.crews.domain.repository.CrewMessagesRepository
import com.fernandocorreia.khepri.feature.crews.domain.repository.CrewSpaceRepository
import com.fernandocorreia.khepri.feature.crews.domain.repository.CrewsRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

@Module
@InstallIn(SingletonComponent::class)
internal abstract class CrewsDataModule {
    @Binds internal abstract fun crews(impl: CrewsRepositoryImpl): CrewsRepository

    @Binds internal abstract fun space(impl: CrewSpaceRepositoryImpl): CrewSpaceRepository

    @Binds internal abstract fun messages(impl: CrewMessagesRepositoryImpl): CrewMessagesRepository

    @Binds internal abstract fun unread(impl: CrewUnreadCounts): CrewUnread

    // The session clears these at sign-out.
    @Binds @IntoSet internal abstract fun outbox(outbox: CrewOutbox): SignOutCleaner

    @Binds @IntoSet internal abstract fun counts(counts: CrewUnreadCounts): SignOutCleaner

    @Binds @IntoSet internal abstract fun pages(pages: CrewPages): SignOutCleaner

    internal companion object {
        @Provides internal fun crewsApi(services: ApiServices): CrewsApi = services.create()

        @Provides internal fun moderationApi(services: ApiServices): ModerationApi = services.create()
    }
}
