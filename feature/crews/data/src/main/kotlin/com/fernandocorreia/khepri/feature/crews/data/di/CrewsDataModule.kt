package com.fernandocorreia.khepri.feature.crews.data.di

import com.fernandocorreia.khepri.core.api.endpoint.CrewsApi
import com.fernandocorreia.khepri.core.network.di.ApiServices
import com.fernandocorreia.khepri.feature.crews.data.repository.CrewsRepositoryImpl
import com.fernandocorreia.khepri.feature.crews.domain.repository.CrewsRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal abstract class CrewsDataModule {
    @Binds internal abstract fun crews(impl: CrewsRepositoryImpl): CrewsRepository

    internal companion object {
        @Provides internal fun crewsApi(services: ApiServices): CrewsApi = services.create()
    }
}
