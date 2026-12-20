package com.fernandocorreia.khepri.feature.settings.data.di

import com.fernandocorreia.khepri.core.api.endpoint.AccountApi
import com.fernandocorreia.khepri.core.api.endpoint.SettingsApi
import com.fernandocorreia.khepri.core.network.di.ApiServices
import com.fernandocorreia.khepri.feature.settings.data.repository.AiProviderRepositoryImpl
import com.fernandocorreia.khepri.feature.settings.data.repository.SettingsRepositoryImpl
import com.fernandocorreia.khepri.feature.settings.domain.repository.AiProviderRepository
import com.fernandocorreia.khepri.feature.settings.domain.repository.SettingsRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal abstract class SettingsDataModule {
    @Binds internal abstract fun repository(impl: SettingsRepositoryImpl): SettingsRepository

    @Binds internal abstract fun aiProvider(impl: AiProviderRepositoryImpl): AiProviderRepository

    internal companion object {
        @Provides internal fun settingsApi(services: ApiServices): SettingsApi = services.create()

        @Provides internal fun accountApi(services: ApiServices): AccountApi = services.create()
    }
}
