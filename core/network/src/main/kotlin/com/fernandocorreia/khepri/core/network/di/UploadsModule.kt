package com.fernandocorreia.khepri.core.network.di

import android.content.Context
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.common.FormPhotos
import com.fernandocorreia.khepri.core.common.PhotoBytes
import com.fernandocorreia.khepri.core.common.PhotoCaptures
import com.fernandocorreia.khepri.core.common.PickedFiles
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.network.multipart.ContentPhotoCaptures
import com.fernandocorreia.khepri.core.network.multipart.ContentPickedFileBodies
import com.fernandocorreia.khepri.core.network.multipart.ContentPickedFiles
import com.fernandocorreia.khepri.core.network.multipart.PickedFileBodies
import com.fernandocorreia.khepri.core.network.multipart.PrivatePhotoBytes
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import java.io.File
import java.time.Clock
import java.time.Duration
import javax.inject.Singleton
import okhttp3.OkHttpClient

/** What any feature that uploads a picked file, a photo or a capture is given. */
@Module
@InstallIn(SingletonComponent::class)
internal object UploadsModule {
    @Provides
    @Singleton
    fun contentPickedFiles(
        @ApplicationContext context: Context,
        dispatchers: DispatcherProvider,
        clock: Clock,
    ): ContentPickedFiles =
        ContentPickedFiles(context.contentResolver, { File(context.cacheDir, "picked-photos") }, dispatchers, clock)

    @Provides fun pickedFiles(files: ContentPickedFiles): PickedFiles = files

    @Provides @IntoSet fun photoCleaner(files: ContentPickedFiles): SignOutCleaner = files

    @Provides
    @Singleton
    @FormPhotos
    fun contentFormPhotos(
        @ApplicationContext context: Context,
        dispatchers: DispatcherProvider,
        clock: Clock,
    ): ContentPickedFiles =
        ContentPickedFiles(
            context.contentResolver,
            { File(context.cacheDir, "form-photos") },
            dispatchers,
            clock,
            longestSide = 1600,
            leftoverMs = Duration.ofDays(1).toMillis(),
        )

    @Provides @FormPhotos fun formPhotos(@FormPhotos files: ContentPickedFiles): PickedFiles = files

    @Provides @IntoSet fun formPhotoCleaner(@FormPhotos files: ContentPickedFiles): SignOutCleaner = files

    @Provides
    fun photoBytes(@DefaultClient client: OkHttpClient, dispatchers: DispatcherProvider): PhotoBytes =
        PrivatePhotoBytes(client, dispatchers)

    @Provides
    @Singleton
    fun contentPhotoCaptures(
        @ApplicationContext context: Context,
        dispatchers: DispatcherProvider,
        clock: Clock,
    ): ContentPhotoCaptures = ContentPhotoCaptures(context, dispatchers, clock)

    @Provides fun photoCaptures(captures: ContentPhotoCaptures): PhotoCaptures = captures

    @Provides @IntoSet fun captureCleaner(captures: ContentPhotoCaptures): SignOutCleaner = captures

    @Provides
    fun bodies(@ApplicationContext context: Context): PickedFileBodies =
        ContentPickedFileBodies(context.contentResolver)
}
