package com.fernandocorreia.khepri.feature.wellbeing.data.di

import com.fernandocorreia.khepri.core.api.endpoint.KnowledgeApi
import com.fernandocorreia.khepri.core.api.endpoint.MindApi
import com.fernandocorreia.khepri.core.common.KnowledgeNotes
import com.fernandocorreia.khepri.core.network.di.ApiServices
import com.fernandocorreia.khepri.feature.wellbeing.data.remote.KnowledgeUploadApi
import com.fernandocorreia.khepri.feature.wellbeing.data.repository.CareRepositoryImpl
import com.fernandocorreia.khepri.feature.wellbeing.data.repository.JournalRepositoryImpl
import com.fernandocorreia.khepri.feature.wellbeing.data.repository.KnowledgeNotesImpl
import com.fernandocorreia.khepri.feature.wellbeing.data.repository.KnowledgeRepositoryImpl
import com.fernandocorreia.khepri.feature.wellbeing.domain.repository.CareRepository
import com.fernandocorreia.khepri.feature.wellbeing.domain.repository.JournalRepository
import com.fernandocorreia.khepri.feature.wellbeing.domain.repository.KnowledgeRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal abstract class WellbeingDataModule {
    @Binds internal abstract fun care(impl: CareRepositoryImpl): CareRepository

    @Binds internal abstract fun journal(impl: JournalRepositoryImpl): JournalRepository

    @Binds internal abstract fun knowledge(impl: KnowledgeRepositoryImpl): KnowledgeRepository

    @Binds internal abstract fun notes(impl: KnowledgeNotesImpl): KnowledgeNotes

    internal companion object {
        @Provides internal fun mindApi(services: ApiServices): MindApi = services.create()

        @Provides internal fun knowledgeApi(services: ApiServices): KnowledgeApi = services.create()

        @Provides internal fun uploadApi(services: ApiServices): KnowledgeUploadApi = services.create()
    }
}
