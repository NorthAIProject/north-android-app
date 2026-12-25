package com.fernandocorreia.khepri.core.network.di

import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.common.FormPhotos
import com.fernandocorreia.khepri.core.common.PhotoBytes
import com.fernandocorreia.khepri.core.network.multipart.ContentPhotoCaptures
import com.fernandocorreia.khepri.core.network.multipart.ContentPickedFiles
import com.fernandocorreia.khepri.core.network.multipart.PhotoLeftovers
import com.fernandocorreia.khepri.core.network.multipart.PrivatePhotoBytes
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient

/** Reading private photos, and clearing the ones left in the cache. */
@Module
@InstallIn(SingletonComponent::class)
internal object PhotosModule {
    @Provides
    fun photoLeftovers(
        picked: ContentPickedFiles,
        @FormPhotos forms: ContentPickedFiles,
        captures: ContentPhotoCaptures,
    ): PhotoLeftovers = PhotoLeftovers(listOf(picked, forms), captures)

    @Provides
    fun photoBytes(@DefaultClient client: OkHttpClient, dispatchers: DispatcherProvider): PhotoBytes =
        PrivatePhotoBytes(client, dispatchers)
}
