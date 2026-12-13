package com.fernandocorreia.khepri.feature.coach.data.di

import android.content.Context
import com.fernandocorreia.khepri.core.api.endpoint.ConversationsApi
import com.fernandocorreia.khepri.core.network.di.ApiServices
import com.fernandocorreia.khepri.feature.coach.data.remote.AttachmentBodies
import com.fernandocorreia.khepri.feature.coach.data.remote.CoachUploadApi
import com.fernandocorreia.khepri.feature.coach.data.remote.ContentAttachmentBodies
import com.fernandocorreia.khepri.feature.coach.data.repository.CoachRepositoryImpl
import com.fernandocorreia.khepri.feature.coach.domain.repository.CoachRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent

/** The repository holds no state: the list and threads live in `AccountSnapshots`, which clears them at sign-out. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class CoachDataModule {
    @Binds internal abstract fun repository(impl: CoachRepositoryImpl): CoachRepository

    internal companion object {
        @Provides internal fun conversationsApi(services: ApiServices): ConversationsApi = services.create()

        @Provides internal fun uploadApi(services: ApiServices): CoachUploadApi = services.create()

        @Provides
        internal fun bodies(@ApplicationContext context: Context): AttachmentBodies =
            ContentAttachmentBodies(context.contentResolver)
    }
}
