package com.fernandocorreia.khepri.di

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.fernandocorreia.khepri.core.common.ApplicationScope
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.navigation.tour.GuidedTour
import com.fernandocorreia.khepri.core.navigation.tour.TourFlagStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.plus

@Module
@InstallIn(SingletonComponent::class)
internal object TourBindings {
    /** Device settings that outlive every account: its own file, never cleared at sign-out. */
    @Provides
    @Singleton
    fun tourFlags(@ApplicationContext context: Context, @ApplicationScope scope: CoroutineScope): TourFlagStore =
        TourFlags(
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = scope + Dispatchers.IO,
            ) {
                context.preferencesDataStoreFile("device")
            }
        )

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
