package com.fernandocorreia.khepri.feature.checkins.data.di

import com.fernandocorreia.khepri.core.api.endpoint.CheckInsApi
import com.fernandocorreia.khepri.core.api.endpoint.InboxApi
import com.fernandocorreia.khepri.core.common.CaptureGateway
import com.fernandocorreia.khepri.core.common.QuickCheckIn
import com.fernandocorreia.khepri.core.common.SharedToInbox
import com.fernandocorreia.khepri.core.network.di.ApiServices
import com.fernandocorreia.khepri.feature.checkins.data.repository.CaptureGatewayImpl
import com.fernandocorreia.khepri.feature.checkins.data.repository.CheckInRepositoryImpl
import com.fernandocorreia.khepri.feature.checkins.data.repository.InboxRepositoryImpl
import com.fernandocorreia.khepri.feature.checkins.data.repository.QuickCheckInImpl
import com.fernandocorreia.khepri.feature.checkins.data.repository.SharedToInboxImpl
import com.fernandocorreia.khepri.feature.checkins.domain.repository.CheckInRepository
import com.fernandocorreia.khepri.feature.checkins.domain.repository.InboxRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal abstract class CheckInsDataModule {
    @Binds internal abstract fun repository(impl: CheckInRepositoryImpl): CheckInRepository

    @Binds internal abstract fun inbox(impl: InboxRepositoryImpl): InboxRepository

    @Binds internal abstract fun capture(impl: CaptureGatewayImpl): CaptureGateway

    @Binds internal abstract fun quickCheckIn(impl: QuickCheckInImpl): QuickCheckIn

    @Binds internal abstract fun sharedToInbox(impl: SharedToInboxImpl): SharedToInbox

    internal companion object {
        @Provides internal fun checkInsApi(services: ApiServices): CheckInsApi = services.create()

        @Provides internal fun inboxApi(services: ApiServices): InboxApi = services.create()
    }
}
