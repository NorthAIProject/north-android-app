package com.fernandocorreia.khepri.feature.progress.data.di

import com.fernandocorreia.khepri.core.api.endpoint.TrainingStatsApi
import com.fernandocorreia.khepri.core.network.di.ApiServices
import com.fernandocorreia.khepri.feature.progress.data.repository.TrainingStatsRepositoryImpl
import com.fernandocorreia.khepri.feature.progress.domain.repository.TrainingStatsRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal abstract class ProgressDataModule {
    @Binds internal abstract fun trainingStats(impl: TrainingStatsRepositoryImpl): TrainingStatsRepository

    internal companion object {
        @Provides internal fun trainingStatsApi(services: ApiServices): TrainingStatsApi = services.create()
    }
}
