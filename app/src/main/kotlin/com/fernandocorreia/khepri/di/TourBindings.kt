package com.fernandocorreia.khepri.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.fernandocorreia.khepri.core.common.ApplicationScope
import com.fernandocorreia.khepri.core.common.OrbHint
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.common.review.ReviewPrompter
import com.fernandocorreia.khepri.core.common.review.ReviewStore
import com.fernandocorreia.khepri.core.navigation.tour.GuidedTour
import com.fernandocorreia.khepri.core.navigation.tour.TourFlagStore
import com.fernandocorreia.khepri.feature.progress.domain.lock.PhotoLockStore
import com.fernandocorreia.khepri.feature.settings.domain.appearance.AppearanceStore
import com.fernandocorreia.khepri.feature.settings.domain.language.LanguageSwitch
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.plus

/** The device's own settings file; one `DataStore` per file. */
@Qualifier @Retention(AnnotationRetention.BINARY) private annotation class DeviceStore

@Module
@InstallIn(SingletonComponent::class)
internal object TourBindings {
    /** Device settings that outlive every account: its own file, never cleared at sign-out. */
    @Provides
    @Singleton
    @DeviceStore
    fun deviceStore(
        @ApplicationContext context: Context,
        @ApplicationScope scope: CoroutineScope,
    ): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            scope = scope + Dispatchers.IO,
        ) {
            context.preferencesDataStoreFile("device")
        }

    @Provides @Singleton fun tourFlags(@DeviceStore store: DataStore<Preferences>): TourFlagStore = TourFlags(store)

    @Provides @Singleton fun orbHint(@DeviceStore store: DataStore<Preferences>): OrbHint = OrbFlag(store)

    @Provides
    @Singleton
    fun photoLock(@DeviceStore store: DataStore<Preferences>): PhotoLockStore = PhotoLockFlag(store)

    @Provides @Singleton fun reviewStore(@DeviceStore store: DataStore<Preferences>): ReviewStore = ReviewFlags(store)

    @Provides
    @Singleton
    fun appearanceStore(@DeviceStore store: DataStore<Preferences>): AppearanceStore = AppearanceFlags(store)

    @Provides fun languageSwitch(switch: AppCompatLanguageSwitch): LanguageSwitch = switch

    /** A prompt that was due goes at sign-out; the record is the device's and stays. */
    @Provides @IntoSet fun reviewCleaner(prompter: ReviewPrompter): SignOutCleaner = prompter

    /** Built with the root's ViewModel at launch, so the flag is read before the tabs first draw. */
    @Provides
    @Singleton
    fun guidedTour(flags: TourFlagStore, @ApplicationScope scope: CoroutineScope): GuidedTour = GuidedTour(flags, scope)

    /** The step on screen goes at sign-out; the finished flag is the device's and stays. */
    @Provides
    @IntoSet
    fun tourCleaner(tour: GuidedTour): SignOutCleaner =
        object : SignOutCleaner {
            override suspend fun afterLogout(reason: SignOutReason) = tour.dismiss()
        }
}
