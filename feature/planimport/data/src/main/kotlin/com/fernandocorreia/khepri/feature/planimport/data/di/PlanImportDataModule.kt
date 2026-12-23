package com.fernandocorreia.khepri.feature.planimport.data.di

import com.fernandocorreia.khepri.core.network.di.ApiServices
import com.fernandocorreia.khepri.feature.planimport.data.remote.PlanUploadApi
import com.fernandocorreia.khepri.feature.planimport.data.repository.MealPlanBuilderImpl
import com.fernandocorreia.khepri.feature.planimport.data.repository.PlanImportRepositoryImpl
import com.fernandocorreia.khepri.feature.planimport.domain.repository.MealPlanBuilder
import com.fernandocorreia.khepri.feature.planimport.domain.repository.PlanImportRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal abstract class PlanImportDataModule {
    @Binds internal abstract fun repository(impl: PlanImportRepositoryImpl): PlanImportRepository

    @Binds internal abstract fun builder(impl: MealPlanBuilderImpl): MealPlanBuilder

    internal companion object {
        @Provides internal fun uploadApi(services: ApiServices): PlanUploadApi = services.create()
    }
}
