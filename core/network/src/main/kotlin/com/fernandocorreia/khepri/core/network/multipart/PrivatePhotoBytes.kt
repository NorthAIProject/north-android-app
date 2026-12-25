package com.fernandocorreia.khepri.core.network.multipart

import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.common.PhotoBytes
import java.io.File
import java.io.IOException
import java.net.URI
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

/** The client's token goes only to the API's own address, so a storage link gets none. */
internal class PrivatePhotoBytes(private val client: OkHttpClient, private val dispatchers: DispatcherProvider) :
    PhotoBytes {
    override suspend fun read(address: String): ByteArray? =
        withContext(dispatchers.io) {
            try {
                val link = address.toHttpUrlOrNull()
                if (link == null) File(URI.create(address)).readBytes()
                else runInterruptible { download(Request.Builder().url(link).cacheControl(NO_STORE).build()) }
            } catch (expected: CancellationException) {
                throw expected
            } catch (expected: IOException) {
                null
            } catch (expected: IllegalArgumentException) {
                // Not the address of a file.
                null
            }
        }

    private fun download(request: Request): ByteArray? =
        client.newCall(request).execute().use { response ->
            val body = response.body.takeIf { response.isSuccessful && it.contentLength() <= MOST_BYTES }
            body?.source()?.let { source ->
                // A server that does not say how much it sends is read up to the limit.
                if (source.request(MOST_BYTES + 1)) null else source.readByteArray()
            }
        }

    private companion object {
        /** The server takes photos of 8 MB. */
        const val MOST_BYTES = 8L * 1024 * 1024
        val NO_STORE = CacheControl.Builder().noStore().build()
    }
}
