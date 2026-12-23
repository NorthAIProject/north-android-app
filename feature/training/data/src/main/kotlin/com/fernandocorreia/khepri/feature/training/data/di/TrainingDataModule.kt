package com.fernandocorreia.khepri.feature.training.data.di

import com.fernandocorreia.khepri.core.api.endpoint.ExercisesApi
import com.fernandocorreia.khepri.core.common.ExerciseCatalog
import com.fernandocorreia.khepri.core.network.di.ApiServices
import com.fernandocorreia.khepri.feature.training.data.repository.RemoteExerciseCatalog
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class TrainingDataModule {
    @Binds internal abstract fun exercises(impl: RemoteExerciseCatalog): ExerciseCatalog

    internal companion object {
        @Provides internal fun exercisesApi(services: ApiServices): ExercisesApi = services.create()
    }
}
