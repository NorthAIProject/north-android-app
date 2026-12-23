package com.fernandocorreia.khepri.feature.planimport.data.di

import com.fernandocorreia.khepri.core.api.endpoint.NutritionApi
import com.fernandocorreia.khepri.core.api.endpoint.TrainingApi
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.network.di.ApiServices
import com.fernandocorreia.khepri.feature.planimport.data.remote.PlanUploadApi
import com.fernandocorreia.khepri.feature.planimport.data.repository.PlanImportRepositoryImpl
import com.fernandocorreia.khepri.feature.planimport.domain.SavedPlans
import com.fernandocorreia.khepri.feature.planimport.domain.repository.PlanImportRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

@Module
@InstallIn(SingletonComponent::class)
internal abstract class PlanImportDataModule {
    @Binds internal abstract fun repository(impl: PlanImportRepositoryImpl): PlanImportRepository

    @Binds @IntoSet internal abstract fun savedPlans(plans: SavedPlans): SignOutCleaner

    internal companion object {
        @Provides internal fun uploadApi(services: ApiServices): PlanUploadApi = services.create()

        @Provides internal fun trainingApi(services: ApiServices): TrainingApi = services.create()

        @Provides internal fun nutritionApi(services: ApiServices): NutritionApi = services.create()
    }
}
