package com.fernandocorreia.khepri.feature.reviews.data.di

import com.fernandocorreia.khepri.core.api.endpoint.ReportsApi
import com.fernandocorreia.khepri.core.api.endpoint.WeeklyApi
import com.fernandocorreia.khepri.core.network.di.ApiServices
import com.fernandocorreia.khepri.feature.reviews.data.repository.RecapRepositoryImpl
import com.fernandocorreia.khepri.feature.reviews.data.repository.ReportRepositoryImpl
import com.fernandocorreia.khepri.feature.reviews.data.repository.WeeklyReviewRepositoryImpl
import com.fernandocorreia.khepri.feature.reviews.domain.repository.RecapRepository
import com.fernandocorreia.khepri.feature.reviews.domain.repository.ReportRepository
import com.fernandocorreia.khepri.feature.reviews.domain.repository.WeeklyReviewRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal abstract class ReviewsDataModule {
    @Binds internal abstract fun recap(impl: RecapRepositoryImpl): RecapRepository

    @Binds internal abstract fun weeklyReview(impl: WeeklyReviewRepositoryImpl): WeeklyReviewRepository

    @Binds internal abstract fun reports(impl: ReportRepositoryImpl): ReportRepository

    internal companion object {
        @Provides internal fun weeklyApi(services: ApiServices): WeeklyApi = services.create()

        @Provides internal fun reportsApi(services: ApiServices): ReportsApi = services.create()
    }
}
