package com.fernandocorreia.khepri.feature.coach.data.di

import com.fernandocorreia.khepri.core.api.endpoint.ConversationsApi
import com.fernandocorreia.khepri.core.api.endpoint.DecisionsApi
import com.fernandocorreia.khepri.core.api.endpoint.ExercisesApi
import com.fernandocorreia.khepri.core.api.endpoint.MemoriesApi
import com.fernandocorreia.khepri.core.network.di.ApiServices
import com.fernandocorreia.khepri.feature.coach.data.remote.CoachUploadApi
import com.fernandocorreia.khepri.feature.coach.data.repository.CoachRepositoryImpl
import com.fernandocorreia.khepri.feature.coach.data.repository.DecisionRepositoryImpl
import com.fernandocorreia.khepri.feature.coach.data.repository.MemoryRepositoryImpl
import com.fernandocorreia.khepri.feature.coach.data.repository.RemoteExerciseCatalog
import com.fernandocorreia.khepri.feature.coach.domain.repository.CoachRepository
import com.fernandocorreia.khepri.feature.coach.domain.repository.DecisionRepository
import com.fernandocorreia.khepri.feature.coach.domain.repository.ExerciseCatalog
import com.fernandocorreia.khepri.feature.coach.domain.repository.MemoryRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** The repository holds no state: the list and threads live in `AccountSnapshots`, which clears them at sign-out. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class CoachDataModule {
    @Binds internal abstract fun repository(impl: CoachRepositoryImpl): CoachRepository

    @Binds internal abstract fun exercises(impl: RemoteExerciseCatalog): ExerciseCatalog

    @Binds internal abstract fun memories(impl: MemoryRepositoryImpl): MemoryRepository

    @Binds internal abstract fun decisions(impl: DecisionRepositoryImpl): DecisionRepository

    internal companion object {
        @Provides internal fun conversationsApi(services: ApiServices): ConversationsApi = services.create()

        @Provides internal fun uploadApi(services: ApiServices): CoachUploadApi = services.create()

        @Provides internal fun exercisesApi(services: ApiServices): ExercisesApi = services.create()

        @Provides internal fun memoriesApi(services: ApiServices): MemoriesApi = services.create()

        @Provides internal fun decisionsApi(services: ApiServices): DecisionsApi = services.create()
    }
}
