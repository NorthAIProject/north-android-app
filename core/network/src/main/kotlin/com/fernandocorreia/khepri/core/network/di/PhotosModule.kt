package com.fernandocorreia.khepri.core.network.di

import android.content.Context
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.common.FormPhotos
import com.fernandocorreia.khepri.core.common.PhotoBytes
import com.fernandocorreia.khepri.core.common.SharedPictures
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.network.multipart.CacheSharedPictures
import com.fernandocorreia.khepri.core.network.multipart.ContentPhotoCaptures
import com.fernandocorreia.khepri.core.network.multipart.ContentPickedFiles
import com.fernandocorreia.khepri.core.network.multipart.PhotoLeftovers
import com.fernandocorreia.khepri.core.network.multipart.PrivatePhotoBytes
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import java.time.Clock
import javax.inject.Provider
import javax.inject.Singleton
import okhttp3.OkHttpClient

/** Reading private photos, pictures to share, and clearing what is left of either in the cache. */
@Module
@InstallIn(SingletonComponent::class)
internal object PhotosModule {
    @Provides
    fun photoLeftovers(
        picked: ContentPickedFiles,
        @FormPhotos forms: ContentPickedFiles,
        captures: ContentPhotoCaptures,
        shared: CacheSharedPictures,
    ): PhotoLeftovers = PhotoLeftovers(listOf(picked, forms), captures, shared)

    @Provides
    @Singleton
    fun cacheSharedPictures(
        @ApplicationContext context: Context,
        dispatchers: DispatcherProvider,
        clock: Clock,
        signedIn: Provider<SignedInState>,
    ): CacheSharedPictures = CacheSharedPictures(context, dispatchers, clock, signedIn)

    @Provides fun sharedPictures(pictures: CacheSharedPictures): SharedPictures = pictures

    @Provides @IntoSet fun sharedPictureCleaner(pictures: CacheSharedPictures): SignOutCleaner = pictures

    @Provides
    fun photoBytes(@DefaultClient client: OkHttpClient, dispatchers: DispatcherProvider): PhotoBytes =
        PrivatePhotoBytes(client, dispatchers)
}
