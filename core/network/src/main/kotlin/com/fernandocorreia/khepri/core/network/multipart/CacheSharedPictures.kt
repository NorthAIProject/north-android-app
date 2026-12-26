package com.fernandocorreia.khepri.core.network.multipart

import android.content.Context
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.common.SharedPictures
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.common.SignedInState
import java.io.File
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.util.UUID
import javax.inject.Provider
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Pictures behind [SharedPictureProvider]. The app one was shared to may read it late, and never says when it has: a
 * picture stays a day, and sign-out empties the folder.
 */
internal class CacheSharedPictures(
    private val context: Context,
    private val dispatchers: DispatcherProvider,
    private val clock: Clock,
    private val signedIn: Provider<SignedInState>,
) : SharedPictures, SignOutCleaner {
    private val shares = SharedPictureProvider.Shares
    private val folder by lazy { shares.file(context) }
    private val writing = Mutex()

    override suspend fun keep(png: ByteArray): String? =
        withContext(dispatchers.io) {
            // Sign-out clears the account before it empties the folder, so nothing is written behind it.
            writing.withLock { if (signedIn.get().account.value == null) null else write(png) }
        }

    private fun write(png: ByteArray): String? =
        try {
            folder.mkdirs()
            clearLeftovers()
            val name = "khepri-${UUID.randomUUID()}.png"
            File(folder, name).writeBytes(png)
            shares.address(context, name)
        } catch (expected: IOException) {
            null
        }

    suspend fun sweep() {
        withContext(dispatchers.io) { clearLeftovers() }
    }

    private fun clearLeftovers() = folder.deleteOlderThan(clock.millis() - Duration.ofDays(1).toMillis())

    override suspend fun afterLogout(reason: SignOutReason) {
        withContext(dispatchers.io) { writing.withLock { folder.deleteRecursively() } }
    }
}
