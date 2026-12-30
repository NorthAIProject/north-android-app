package com.fernandocorreia.khepri.di

import com.fernandocorreia.khepri.core.common.FitnessSource
import com.fernandocorreia.khepri.demo.DemoFitnessSource
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal interface FitnessBindings {
    @Binds fun fitnessSource(impl: DemoFitnessSource): FitnessSource
}
