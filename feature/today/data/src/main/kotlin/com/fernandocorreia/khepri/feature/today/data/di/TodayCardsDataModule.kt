package com.fernandocorreia.khepri.feature.today.data.di

import com.fernandocorreia.khepri.core.api.endpoint.FirstWeekApi
import com.fernandocorreia.khepri.core.api.endpoint.HealthApi
import com.fernandocorreia.khepri.core.api.endpoint.NewsApi
import com.fernandocorreia.khepri.core.api.endpoint.OutreachApi
import com.fernandocorreia.khepri.core.api.endpoint.SorenessApi
import com.fernandocorreia.khepri.core.network.di.ApiServices
import com.fernandocorreia.khepri.feature.today.data.repository.BodyRepositoryImpl
import com.fernandocorreia.khepri.feature.today.data.repository.TodayCardsRepositoryImpl
import com.fernandocorreia.khepri.feature.today.domain.repository.BodyRepository
import com.fernandocorreia.khepri.feature.today.domain.repository.TodayCardsRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Today's live cards and the body sheet. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class TodayCardsDataModule {
    @Binds internal abstract fun cards(impl: TodayCardsRepositoryImpl): TodayCardsRepository

    @Binds internal abstract fun body(impl: BodyRepositoryImpl): BodyRepository

    internal companion object {
        @Provides internal fun firstWeekApi(services: ApiServices): FirstWeekApi = services.create()

        @Provides internal fun outreachApi(services: ApiServices): OutreachApi = services.create()

        @Provides internal fun newsApi(services: ApiServices): NewsApi = services.create()

        @Provides internal fun sorenessApi(services: ApiServices): SorenessApi = services.create()

        @Provides internal fun healthApi(services: ApiServices): HealthApi = services.create()
    }
}
