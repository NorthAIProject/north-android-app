package com.fernandocorreia.khepri.core.network.di

import com.fernandocorreia.khepri.core.api.endpoint.BlocksApi
import com.fernandocorreia.khepri.core.api.endpoint.CalculatorApi
import com.fernandocorreia.khepri.core.api.endpoint.CaptureApi
import com.fernandocorreia.khepri.core.api.endpoint.CareApi
import com.fernandocorreia.khepri.core.api.endpoint.GoalsApi
import com.fernandocorreia.khepri.core.api.endpoint.HealthApi
import com.fernandocorreia.khepri.core.api.endpoint.HorizonApi
import com.fernandocorreia.khepri.core.api.endpoint.InsightsApi
import com.fernandocorreia.khepri.core.api.endpoint.NutritionApi
import com.fernandocorreia.khepri.core.api.endpoint.RecapApi
import com.fernandocorreia.khepri.core.api.endpoint.SettingsApi
import com.fernandocorreia.khepri.core.api.endpoint.TrainingApi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Interfaces more than one feature calls: each feature providing its own would be a duplicate binding. */
@Suppress("TooManyFunctions") // One line for each interface.
@Module
@InstallIn(SingletonComponent::class)
internal object SharedApiModule {
    @Provides fun blocksApi(services: ApiServices): BlocksApi = services.create()

    @Provides fun calculatorApi(services: ApiServices): CalculatorApi = services.create()

    @Provides fun captureApi(services: ApiServices): CaptureApi = services.create()

    @Provides fun careApi(services: ApiServices): CareApi = services.create()

    @Provides fun goalsApi(services: ApiServices): GoalsApi = services.create()

    @Provides fun healthApi(services: ApiServices): HealthApi = services.create()

    @Provides fun horizonApi(services: ApiServices): HorizonApi = services.create()

    @Provides fun insightsApi(services: ApiServices): InsightsApi = services.create()

    @Provides fun nutritionApi(services: ApiServices): NutritionApi = services.create()

    @Provides fun recapApi(services: ApiServices): RecapApi = services.create()

    @Provides fun settingsApi(services: ApiServices): SettingsApi = services.create()

    @Provides fun trainingApi(services: ApiServices): TrainingApi = services.create()
}
