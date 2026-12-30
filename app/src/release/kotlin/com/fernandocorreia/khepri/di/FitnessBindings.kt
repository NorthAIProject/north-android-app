package com.fernandocorreia.khepri.di

import com.fernandocorreia.khepri.core.common.FitnessSource
import com.fernandocorreia.khepri.core.model.FitnessSnapshot
import com.fernandocorreia.khepri.core.model.Outcome
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.LocalDate

/** Release has nowhere to read movement from until Health Connect is wired, so it shows nothing of Fitness. */
@Module
@InstallIn(SingletonComponent::class)
internal object FitnessBindings {
    @Provides
    fun fitnessSource(): FitnessSource =
        object : FitnessSource {
            override val isAvailable = false

            override suspend fun read(today: LocalDate): Outcome<FitnessSnapshot> = Outcome.Ok(FitnessSnapshot())
        }
}
