package com.fernandocorreia.khepri.feature.settings.data.di

import com.fernandocorreia.khepri.core.api.endpoint.AccountApi
import com.fernandocorreia.khepri.core.api.endpoint.FitnessApi
import com.fernandocorreia.khepri.core.api.endpoint.SettingsApi
import com.fernandocorreia.khepri.core.common.AccountUnits
import com.fernandocorreia.khepri.core.network.di.ApiServices
import com.fernandocorreia.khepri.feature.settings.data.remote.ContentExportDocuments
import com.fernandocorreia.khepri.feature.settings.data.remote.ExportApi
import com.fernandocorreia.khepri.feature.settings.data.remote.ExportDocuments
import com.fernandocorreia.khepri.feature.settings.data.repository.AccountSettingsRepositoryImpl
import com.fernandocorreia.khepri.feature.settings.data.repository.AgentsRepositoryImpl
import com.fernandocorreia.khepri.feature.settings.data.repository.AiProviderRepositoryImpl
import com.fernandocorreia.khepri.feature.settings.data.repository.CalendarRepositoryImpl
import com.fernandocorreia.khepri.feature.settings.data.repository.ExportRepositoryImpl
import com.fernandocorreia.khepri.feature.settings.data.repository.SettingsRepositoryImpl
import com.fernandocorreia.khepri.feature.settings.data.repository.StoredUnits
import com.fernandocorreia.khepri.feature.settings.data.repository.StravaRepositoryImpl
import com.fernandocorreia.khepri.feature.settings.data.repository.TelegramRepositoryImpl
import com.fernandocorreia.khepri.feature.settings.domain.repository.AccountSettingsRepository
import com.fernandocorreia.khepri.feature.settings.domain.repository.AgentsRepository
import com.fernandocorreia.khepri.feature.settings.domain.repository.AiProviderRepository
import com.fernandocorreia.khepri.feature.settings.domain.repository.CalendarRepository
import com.fernandocorreia.khepri.feature.settings.domain.repository.ExportRepository
import com.fernandocorreia.khepri.feature.settings.domain.repository.SettingsRepository
import com.fernandocorreia.khepri.feature.settings.domain.repository.StravaRepository
import com.fernandocorreia.khepri.feature.settings.domain.repository.TelegramRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal abstract class SettingsDataModule {
    @Binds internal abstract fun repository(impl: SettingsRepositoryImpl): SettingsRepository

    @Binds internal abstract fun units(impl: StoredUnits): AccountUnits

    @Binds internal abstract fun accountSettings(impl: AccountSettingsRepositoryImpl): AccountSettingsRepository

    @Binds internal abstract fun aiProvider(impl: AiProviderRepositoryImpl): AiProviderRepository

    @Binds internal abstract fun agents(impl: AgentsRepositoryImpl): AgentsRepository

    @Binds internal abstract fun telegram(impl: TelegramRepositoryImpl): TelegramRepository

    @Binds internal abstract fun calendar(impl: CalendarRepositoryImpl): CalendarRepository

    @Binds internal abstract fun export(impl: ExportRepositoryImpl): ExportRepository

    @Binds internal abstract fun exportDocuments(impl: ContentExportDocuments): ExportDocuments

    @Binds internal abstract fun strava(impl: StravaRepositoryImpl): StravaRepository

    internal companion object {
        @Provides internal fun settingsApi(services: ApiServices): SettingsApi = services.create()

        @Provides internal fun accountApi(services: ApiServices): AccountApi = services.create()

        @Provides internal fun exportApi(services: ApiServices): ExportApi = services.create()

        @Provides internal fun fitnessApi(services: ApiServices): FitnessApi = services.create()
    }
}
