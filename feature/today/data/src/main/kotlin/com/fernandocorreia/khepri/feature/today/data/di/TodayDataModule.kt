package com.fernandocorreia.khepri.feature.today.data.di

import com.fernandocorreia.khepri.core.api.endpoint.CaffeineApi
import com.fernandocorreia.khepri.core.api.endpoint.DailyPostsApi
import com.fernandocorreia.khepri.core.api.endpoint.DayApi
import com.fernandocorreia.khepri.core.api.endpoint.FastingApi
import com.fernandocorreia.khepri.core.api.endpoint.NudgesApi
import com.fernandocorreia.khepri.core.api.endpoint.ScreenTimeApi
import com.fernandocorreia.khepri.core.api.endpoint.SupplementsApi
import com.fernandocorreia.khepri.core.api.endpoint.TodayApi
import com.fernandocorreia.khepri.core.api.endpoint.TrackersApi
import com.fernandocorreia.khepri.core.common.DayAtAGlance
import com.fernandocorreia.khepri.core.network.di.ApiServices
import com.fernandocorreia.khepri.feature.today.data.repository.DailyPostRepositoryImpl
import com.fernandocorreia.khepri.feature.today.data.repository.DayAtAGlanceImpl
import com.fernandocorreia.khepri.feature.today.data.repository.DayLogRepositoryImpl
import com.fernandocorreia.khepri.feature.today.data.repository.NudgeRepositoryImpl
import com.fernandocorreia.khepri.feature.today.data.repository.TodayRepositoryImpl
import com.fernandocorreia.khepri.feature.today.data.repository.YourWeekRepositoryImpl
import com.fernandocorreia.khepri.feature.today.domain.repository.DailyPostRepository
import com.fernandocorreia.khepri.feature.today.domain.repository.DayLogRepository
import com.fernandocorreia.khepri.feature.today.domain.repository.NudgeRepository
import com.fernandocorreia.khepri.feature.today.domain.repository.TodayRepository
import com.fernandocorreia.khepri.feature.today.domain.repository.YourWeekRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal abstract class TodayDataModule {
    @Binds internal abstract fun repository(impl: TodayRepositoryImpl): TodayRepository

    @Binds internal abstract fun log(impl: DayLogRepositoryImpl): DayLogRepository

    @Binds internal abstract fun glance(impl: DayAtAGlanceImpl): DayAtAGlance

    @Binds internal abstract fun nudges(impl: NudgeRepositoryImpl): NudgeRepository

    @Binds internal abstract fun yourWeek(impl: YourWeekRepositoryImpl): YourWeekRepository

    @Binds internal abstract fun dailyPosts(impl: DailyPostRepositoryImpl): DailyPostRepository

    internal companion object {
        @Provides internal fun todayApi(services: ApiServices): TodayApi = services.create()

        @Provides internal fun dayApi(services: ApiServices): DayApi = services.create()

        @Provides internal fun fastingApi(services: ApiServices): FastingApi = services.create()

        @Provides internal fun caffeineApi(services: ApiServices): CaffeineApi = services.create()

        @Provides internal fun supplementsApi(services: ApiServices): SupplementsApi = services.create()

        @Provides internal fun screenTimeApi(services: ApiServices): ScreenTimeApi = services.create()

        @Provides internal fun trackersApi(services: ApiServices): TrackersApi = services.create()

        @Provides internal fun nudgesApi(services: ApiServices): NudgesApi = services.create()

        @Provides internal fun dailyPostsApi(services: ApiServices): DailyPostsApi = services.create()
    }
}
