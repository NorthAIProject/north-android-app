package com.fernandocorreia.khepri.feature.progress.data.di

import com.fernandocorreia.khepri.core.api.endpoint.ProgressApi
import com.fernandocorreia.khepri.core.api.endpoint.StatsApi
import com.fernandocorreia.khepri.core.api.endpoint.TrainingStatsApi
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.network.di.ApiServices
import com.fernandocorreia.khepri.feature.progress.data.photo.FaceDetection
import com.fernandocorreia.khepri.feature.progress.data.photo.MaskedPhotoCopies
import com.fernandocorreia.khepri.feature.progress.data.photo.MlKitFaceDetection
import com.fernandocorreia.khepri.feature.progress.data.photo.PhoneFaceFinder
import com.fernandocorreia.khepri.feature.progress.data.remote.ProgressUploadApi
import com.fernandocorreia.khepri.feature.progress.data.repository.AreaPageRepositoryImpl
import com.fernandocorreia.khepri.feature.progress.data.repository.BodyScanRepositoryImpl
import com.fernandocorreia.khepri.feature.progress.data.repository.CheckPersonRepositoryImpl
import com.fernandocorreia.khepri.feature.progress.data.repository.FitnessBodyRepositoryImpl
import com.fernandocorreia.khepri.feature.progress.data.repository.GoalRepositoryImpl
import com.fernandocorreia.khepri.feature.progress.data.repository.HorizonRepositoryImpl
import com.fernandocorreia.khepri.feature.progress.data.repository.InsightsRepositoryImpl
import com.fernandocorreia.khepri.feature.progress.data.repository.ProgressCheckRepositoryImpl
import com.fernandocorreia.khepri.feature.progress.data.repository.TrainingStatsRepositoryImpl
import com.fernandocorreia.khepri.feature.progress.domain.lock.PhotoLock
import com.fernandocorreia.khepri.feature.progress.domain.photo.FaceFinder
import com.fernandocorreia.khepri.feature.progress.domain.photo.PhotoCopies
import com.fernandocorreia.khepri.feature.progress.domain.repository.AreaPageRepository
import com.fernandocorreia.khepri.feature.progress.domain.repository.BodyScanRepository
import com.fernandocorreia.khepri.feature.progress.domain.repository.CheckPersonRepository
import com.fernandocorreia.khepri.feature.progress.domain.repository.FitnessBodyRepository
import com.fernandocorreia.khepri.feature.progress.domain.repository.GoalRepository
import com.fernandocorreia.khepri.feature.progress.domain.repository.HorizonRepository
import com.fernandocorreia.khepri.feature.progress.domain.repository.InsightsRepository
import com.fernandocorreia.khepri.feature.progress.domain.repository.ProgressCheckRepository
import com.fernandocorreia.khepri.feature.progress.domain.repository.TrainingStatsRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

@Suppress("TooManyFunctions") // One line for each binding.
@Module
@InstallIn(SingletonComponent::class)
internal abstract class ProgressDataModule {
    @Binds internal abstract fun trainingStats(impl: TrainingStatsRepositoryImpl): TrainingStatsRepository

    @Binds internal abstract fun insights(impl: InsightsRepositoryImpl): InsightsRepository

    @Binds internal abstract fun areaPages(impl: AreaPageRepositoryImpl): AreaPageRepository

    @Binds internal abstract fun goals(impl: GoalRepositoryImpl): GoalRepository

    @Binds internal abstract fun horizon(impl: HorizonRepositoryImpl): HorizonRepository

    @Binds internal abstract fun progressChecks(impl: ProgressCheckRepositoryImpl): ProgressCheckRepository

    @Binds internal abstract fun bodyScans(impl: BodyScanRepositoryImpl): BodyScanRepository

    @Binds internal abstract fun checkPerson(impl: CheckPersonRepositoryImpl): CheckPersonRepository

    @Binds internal abstract fun photoCopies(impl: MaskedPhotoCopies): PhotoCopies

    @Binds internal abstract fun faceFinder(impl: PhoneFaceFinder): FaceFinder

    @Binds internal abstract fun faceDetection(impl: MlKitFaceDetection): FaceDetection

    @Binds @IntoSet internal abstract fun photoLock(lock: PhotoLock): SignOutCleaner

    @Binds internal abstract fun fitnessBody(impl: FitnessBodyRepositoryImpl): FitnessBodyRepository

    internal companion object {
        @Provides internal fun trainingStatsApi(services: ApiServices): TrainingStatsApi = services.create()

        @Provides internal fun statsApi(services: ApiServices): StatsApi = services.create()

        @Provides internal fun progressApi(services: ApiServices): ProgressApi = services.create()

        @Provides internal fun progressUploadApi(services: ApiServices): ProgressUploadApi = services.create()
    }
}
