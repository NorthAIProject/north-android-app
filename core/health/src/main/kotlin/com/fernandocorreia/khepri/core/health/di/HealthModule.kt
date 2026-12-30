package com.fernandocorreia.khepri.core.health.di

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.fernandocorreia.khepri.core.common.ApplicationScope
import com.fernandocorreia.khepri.core.common.FitnessSource
import com.fernandocorreia.khepri.core.common.HealthConnection
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.health.FromHealthConnect
import com.fernandocorreia.khepri.core.health.fitness.HealthFitnessSource
import com.fernandocorreia.khepri.core.health.read.HealthConnectRecords
import com.fernandocorreia.khepri.core.health.read.HealthRecords
import com.fernandocorreia.khepri.core.health.sync.HealthSync
import com.fernandocorreia.khepri.core.health.sync.HealthSyncStore
import com.fernandocorreia.khepri.core.health.sync.InFront
import com.fernandocorreia.khepri.core.health.sync.ProcessInFront
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Provider
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.plus

@Module
@InstallIn(SingletonComponent::class)
internal abstract class HealthModule {
    @Binds @Singleton internal abstract fun records(impl: HealthConnectRecords): HealthRecords

    @Binds internal abstract fun inFront(impl: ProcessInFront): InFront

    @Binds internal abstract fun connection(sync: HealthSync): HealthConnection

    @Binds @FromHealthConnect internal abstract fun fitness(source: HealthFitnessSource): FitnessSource

    @Binds @IntoSet internal abstract fun cleaner(store: HealthSyncStore): SignOutCleaner

    internal companion object {
        @Provides
        @Singleton
        fun store(
            @ApplicationContext context: Context,
            @ApplicationScope scope: CoroutineScope,
            signedIn: Provider<SignedInState>,
        ): HealthSyncStore =
            HealthSyncStore(
                PreferenceDataStoreFactory.create(
                    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                    scope = scope + Dispatchers.IO,
                ) {
                    context.preferencesDataStoreFile("health")
                },
                signedIn,
            )
    }
}
