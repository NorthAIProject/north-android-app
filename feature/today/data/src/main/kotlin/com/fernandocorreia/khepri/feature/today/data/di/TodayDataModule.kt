package com.fernandocorreia.khepri.feature.today.data.di

import com.fernandocorreia.khepri.core.api.endpoint.CaffeineApi
import com.fernandocorreia.khepri.core.api.endpoint.DayApi
import com.fernandocorreia.khepri.core.api.endpoint.FastingApi
import com.fernandocorreia.khepri.core.api.endpoint.ScreenTimeApi
import com.fernandocorreia.khepri.core.api.endpoint.SupplementsApi
import com.fernandocorreia.khepri.core.api.endpoint.TodayApi
import com.fernandocorreia.khepri.core.api.endpoint.TrackersApi
import com.fernandocorreia.khepri.core.network.di.ApiServices
import com.fernandocorreia.khepri.feature.today.data.repository.DayLogRepositoryImpl
import com.fernandocorreia.khepri.feature.today.data.repository.TodayRepositoryImpl
import com.fernandocorreia.khepri.feature.today.domain.repository.DayLogRepository
import com.fernandocorreia.khepri.feature.today.domain.repository.TodayRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal abstract class TodayDataModule {
    @Binds internal abstract fun repository(impl: TodayRepositoryImpl): TodayRepository

    @Binds internal abstract fun log(impl: DayLogRepositoryImpl): DayLogRepository

    internal companion object {
        @Provides internal fun todayApi(services: ApiServices): TodayApi = services.create()

        @Provides internal fun dayApi(services: ApiServices): DayApi = services.create()

        @Provides internal fun fastingApi(services: ApiServices): FastingApi = services.create()

        @Provides internal fun caffeineApi(services: ApiServices): CaffeineApi = services.create()

        @Provides internal fun supplementsApi(services: ApiServices): SupplementsApi = services.create()

        @Provides internal fun screenTimeApi(services: ApiServices): ScreenTimeApi = services.create()

        @Provides internal fun trackersApi(services: ApiServices): TrackersApi = services.create()
    }
}
