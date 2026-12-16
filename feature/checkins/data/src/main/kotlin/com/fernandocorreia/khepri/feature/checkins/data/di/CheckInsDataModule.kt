package com.fernandocorreia.khepri.feature.checkins.data.di

import com.fernandocorreia.khepri.core.api.endpoint.CheckInsApi
import com.fernandocorreia.khepri.core.api.endpoint.GoalsApi
import com.fernandocorreia.khepri.core.network.di.ApiServices
import com.fernandocorreia.khepri.feature.checkins.data.repository.CheckInRepositoryImpl
import com.fernandocorreia.khepri.feature.checkins.domain.repository.CheckInRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal abstract class CheckInsDataModule {
    @Binds internal abstract fun repository(impl: CheckInRepositoryImpl): CheckInRepository

    internal companion object {
        @Provides internal fun checkInsApi(services: ApiServices): CheckInsApi = services.create()

        @Provides internal fun goalsApi(services: ApiServices): GoalsApi = services.create()
    }
}
