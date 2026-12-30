package com.fernandocorreia.khepri.di

import com.fernandocorreia.khepri.core.common.FitnessSource
import com.fernandocorreia.khepri.core.health.FromHealthConnect
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal interface FitnessBindings {
    @Binds fun fitnessSource(@FromHealthConnect source: FitnessSource): FitnessSource
}
