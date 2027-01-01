package com.fernandocorreia.khepri.feature.training.data.di

import com.fernandocorreia.khepri.core.api.endpoint.ActivityApi
import com.fernandocorreia.khepri.core.api.endpoint.BodyApi
import com.fernandocorreia.khepri.core.api.endpoint.ExercisesApi
import com.fernandocorreia.khepri.core.common.ExerciseCatalog
import com.fernandocorreia.khepri.core.common.PlannedSessions
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.common.WorkoutDays
import com.fernandocorreia.khepri.core.network.di.ApiServices
import com.fernandocorreia.khepri.feature.training.data.repository.ActivityRepositoryImpl
import com.fernandocorreia.khepri.feature.training.data.repository.ExerciseFinderImpl
import com.fernandocorreia.khepri.feature.training.data.repository.HeldTraining
import com.fernandocorreia.khepri.feature.training.data.repository.IntakeRepositoryImpl
import com.fernandocorreia.khepri.feature.training.data.repository.LibraryRepositoryImpl
import com.fernandocorreia.khepri.feature.training.data.repository.MuscleRepositoryImpl
import com.fernandocorreia.khepri.feature.training.data.repository.PlannedWorkoutDays
import com.fernandocorreia.khepri.feature.training.data.repository.RefreshedSessions
import com.fernandocorreia.khepri.feature.training.data.repository.RemoteExerciseCatalog
import com.fernandocorreia.khepri.feature.training.data.repository.TrainingRepositoryImpl
import com.fernandocorreia.khepri.feature.training.data.repository.WeekRepositoryImpl
import com.fernandocorreia.khepri.feature.training.domain.repository.ActivityRepository
import com.fernandocorreia.khepri.feature.training.domain.repository.ExerciseFinder
import com.fernandocorreia.khepri.feature.training.domain.repository.IntakeRepository
import com.fernandocorreia.khepri.feature.training.domain.repository.LibraryRepository
import com.fernandocorreia.khepri.feature.training.domain.repository.MuscleRepository
import com.fernandocorreia.khepri.feature.training.domain.repository.TrainingRepository
import com.fernandocorreia.khepri.feature.training.domain.repository.WeekRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

@Module
@InstallIn(SingletonComponent::class)
internal abstract class TrainingDataModule {
    @Binds internal abstract fun exercises(impl: RemoteExerciseCatalog): ExerciseCatalog

    @Binds internal abstract fun repository(impl: TrainingRepositoryImpl): TrainingRepository

    @Binds internal abstract fun workoutDays(impl: PlannedWorkoutDays): WorkoutDays

    @Binds internal abstract fun plannedSessions(impl: RefreshedSessions): PlannedSessions

    @Binds internal abstract fun weeks(impl: WeekRepositoryImpl): WeekRepository

    @Binds internal abstract fun intake(impl: IntakeRepositoryImpl): IntakeRepository

    @Binds internal abstract fun finder(impl: ExerciseFinderImpl): ExerciseFinder

    @Binds internal abstract fun activities(impl: ActivityRepositoryImpl): ActivityRepository

    @Binds internal abstract fun library(impl: LibraryRepositoryImpl): LibraryRepository

    @Binds internal abstract fun muscles(impl: MuscleRepositoryImpl): MuscleRepository

    @Binds @IntoSet internal abstract fun heldCleaner(impl: HeldTraining): SignOutCleaner

    internal companion object {
        @Provides internal fun exercisesApi(services: ApiServices): ExercisesApi = services.create()

        @Provides internal fun bodyApi(services: ApiServices): BodyApi = services.create()

        @Provides internal fun activityApi(services: ApiServices): ActivityApi = services.create()
    }
}
