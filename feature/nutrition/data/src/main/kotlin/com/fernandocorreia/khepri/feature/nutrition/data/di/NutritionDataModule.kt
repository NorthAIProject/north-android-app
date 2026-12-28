package com.fernandocorreia.khepri.feature.nutrition.data.di

import com.fernandocorreia.khepri.core.api.endpoint.CalculatorApi
import com.fernandocorreia.khepri.core.network.di.ApiServices
import com.fernandocorreia.khepri.feature.nutrition.data.remote.PlateUploadApi
import com.fernandocorreia.khepri.feature.nutrition.data.repository.BodyAndGoalRepositoryImpl
import com.fernandocorreia.khepri.feature.nutrition.data.repository.FoodLogRepositoryImpl
import com.fernandocorreia.khepri.feature.nutrition.data.repository.IngredientRepositoryImpl
import com.fernandocorreia.khepri.feature.nutrition.data.repository.MealPlanRepositoryImpl
import com.fernandocorreia.khepri.feature.nutrition.data.repository.MealPlansRepositoryImpl
import com.fernandocorreia.khepri.feature.nutrition.data.repository.PlateScannerImpl
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.BodyAndGoalRepository
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.FoodLogRepository
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.IngredientRepository
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.MealPlanRepository
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.MealPlansRepository
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.MealReader
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.PlateScanner
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal abstract class NutritionDataModule {
    @Binds internal abstract fun log(impl: FoodLogRepositoryImpl): FoodLogRepository

    @Binds internal abstract fun ingredients(impl: IngredientRepositoryImpl): IngredientRepository

    @Binds internal abstract fun reader(impl: IngredientRepositoryImpl): MealReader

    @Binds internal abstract fun scanner(impl: PlateScannerImpl): PlateScanner

    @Binds internal abstract fun plans(impl: MealPlansRepositoryImpl): MealPlansRepository

    @Binds internal abstract fun plan(impl: MealPlanRepositoryImpl): MealPlanRepository

    @Binds internal abstract fun bodyAndGoal(impl: BodyAndGoalRepositoryImpl): BodyAndGoalRepository

    internal companion object {
        @Provides internal fun calculatorApi(services: ApiServices): CalculatorApi = services.create()

        @Provides internal fun plateUploadApi(services: ApiServices): PlateUploadApi = services.create()
    }
}
