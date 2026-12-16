package com.fernandocorreia.khepri.feature.onboarding.data.di

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.fernandocorreia.khepri.core.api.endpoint.OnboardingApi
import com.fernandocorreia.khepri.core.common.ApplicationScope
import com.fernandocorreia.khepri.core.common.OnboardingGateway
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.network.di.ApiServices
import com.fernandocorreia.khepri.feature.onboarding.data.local.WizardDraftStore
import com.fernandocorreia.khepri.feature.onboarding.data.repository.OnboardingRepositoryImpl
import com.fernandocorreia.khepri.feature.onboarding.domain.repository.OnboardingRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Provider
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.plus

@Module
@InstallIn(SingletonComponent::class)
internal abstract class OnboardingDataModule {
    @Binds internal abstract fun repository(impl: OnboardingRepositoryImpl): OnboardingRepository

    @Binds @IntoSet internal abstract fun draftCleaner(store: WizardDraftStore): SignOutCleaner

    internal companion object {
        @Provides internal fun api(services: ApiServices): OnboardingApi = services.create()

        @Provides
        @Singleton
        internal fun drafts(
            @ApplicationContext context: Context,
            @ApplicationScope scope: CoroutineScope,
            gateway: Provider<OnboardingGateway>,
        ): WizardDraftStore =
            WizardDraftStore(
                PreferenceDataStoreFactory.create(
                    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                    scope = scope + Dispatchers.IO,
                ) {
                    context.preferencesDataStoreFile("onboarding_drafts")
                },
                gateway,
            )
    }
}
