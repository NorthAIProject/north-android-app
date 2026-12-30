package com.fernandocorreia.khepri.di

import com.fernandocorreia.khepri.core.common.FitnessSource
import com.fernandocorreia.khepri.core.common.FitnessSpan
import com.fernandocorreia.khepri.core.health.FromHealthConnect
import com.fernandocorreia.khepri.core.model.FitnessSnapshot
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.demo.DemoFitnessSource
import com.fernandocorreia.khepri.demo.DemoHealth
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.LocalDate

/** Health Connect as in release, until a launch asks for the made-up movement. */
@Module
@InstallIn(SingletonComponent::class)
internal object FitnessBindings {
    @Provides
    fun fitnessSource(demo: DemoFitnessSource, @FromHealthConnect phone: FitnessSource): FitnessSource =
        object : FitnessSource {
            private val source
                get() = if (DemoHealth.isOn) demo else phone

            override val isAvailable
                get() = source.isAvailable

            override suspend fun read(today: LocalDate, span: FitnessSpan): Outcome<FitnessSnapshot> =
                source.read(today, span)
        }
}
