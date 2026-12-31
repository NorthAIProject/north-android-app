package com.fernandocorreia.khepri.feature.crews.data.di

import com.fernandocorreia.khepri.core.api.endpoint.CrewsApi
import com.fernandocorreia.khepri.core.api.endpoint.ModerationApi
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.network.di.ApiServices
import com.fernandocorreia.khepri.feature.crews.data.repository.CrewMessagesRepositoryImpl
import com.fernandocorreia.khepri.feature.crews.data.repository.CrewSpaceRepositoryImpl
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

    // The session clears it at sign-out.
    @Binds @IntoSet internal abstract fun outbox(outbox: CrewOutbox): SignOutCleaner

    internal companion object {
        @Provides internal fun crewsApi(services: ApiServices): CrewsApi = services.create()

        @Provides internal fun moderationApi(services: ApiServices): ModerationApi = services.create()
    }
}
