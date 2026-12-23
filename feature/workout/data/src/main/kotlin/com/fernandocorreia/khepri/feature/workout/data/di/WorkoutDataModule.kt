package com.fernandocorreia.khepri.feature.workout.data.di

import com.fernandocorreia.khepri.core.api.endpoint.HorizonApi
import com.fernandocorreia.khepri.core.api.endpoint.LiftsApi
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.network.di.ApiServices
import com.fernandocorreia.khepri.feature.workout.data.local.RoomOwedEnds
import com.fernandocorreia.khepri.feature.workout.data.local.RoomWorkoutStore
import com.fernandocorreia.khepri.feature.workout.data.remote.RemoteLiftSets
import com.fernandocorreia.khepri.feature.workout.data.remote.RemoteWorkoutRecaps
import com.fernandocorreia.khepri.feature.workout.data.remote.RemoteWorkoutTimer
import com.fernandocorreia.khepri.feature.workout.domain.WorkoutHolder
import com.fernandocorreia.khepri.feature.workout.domain.repository.WorkoutRecaps
import com.fernandocorreia.khepri.feature.workout.domain.session.FinishedWorkouts
import com.fernandocorreia.khepri.feature.workout.domain.session.LiftSets
import com.fernandocorreia.khepri.feature.workout.domain.session.OwedEnds
import com.fernandocorreia.khepri.feature.workout.domain.session.WorkoutStore
import com.fernandocorreia.khepri.feature.workout.domain.session.WorkoutTimer
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

@Module
@InstallIn(SingletonComponent::class)
internal abstract class WorkoutDataModule {
    @Binds internal abstract fun timer(impl: RemoteWorkoutTimer): WorkoutTimer

    @Binds internal abstract fun lifts(impl: RemoteLiftSets): LiftSets

    @Binds internal abstract fun recaps(impl: RemoteWorkoutRecaps): WorkoutRecaps

    @Binds internal abstract fun ends(impl: RoomOwedEnds): OwedEnds

    @Binds internal abstract fun store(impl: RoomWorkoutStore): WorkoutStore

    @Binds @IntoSet internal abstract fun cleaner(impl: WorkoutHolder): SignOutCleaner

    internal companion object {
        @Provides internal fun horizonApi(services: ApiServices): HorizonApi = services.create()

        @Provides internal fun liftsApi(services: ApiServices): LiftsApi = services.create()

        /** Health Connect arrives in Phase 4. */
        @Provides internal fun finished(): FinishedWorkouts = FinishedWorkouts { _, _ -> }
    }
}
