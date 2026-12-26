package com.fernandocorreia.khepri.core.network.multipart

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.common.PhotoCaptures
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.common.SignOutReason
import java.io.File
import java.io.IOException
import java.time.Clock
import java.util.UUID
import kotlinx.coroutines.withContext

/**
 * Captures behind [CapturedPhotoProvider]. A capture is discarded once read; one left over an hour by a process that
 * died goes with the next or at launch, and sign-out empties the folder.
 */
internal class ContentPhotoCaptures(
    private val context: Context,
    private val dispatchers: DispatcherProvider,
    private val clock: Clock,
) : PhotoCaptures, SignOutCleaner {
    private val captures = CapturedPhotoProvider.Captures
    private val folder by lazy { captures.file(context) }

    override suspend fun create(): String? =
        withContext(dispatchers.io) {
            try {
                folder.mkdirs()
                clearLeftovers()
                val name = "capture-${UUID.randomUUID()}.jpg"
                File(folder, name).createNewFile()
                captures.address(context, name)
            } catch (expected: IOException) {
                null
            }
        }

    suspend fun sweep() {
        withContext(dispatchers.io) { clearLeftovers() }
    }

    private fun clearLeftovers() = folder.deleteOlderThan(clock.millis() - ContentPickedFiles.LEFTOVER_MS)

    override suspend fun discard(uri: String) {
        @SuppressLint("UseKtx") // core-ktx is not in the catalog; a new dependency needs the owner.
        val name = Uri.parse(uri).lastPathSegment?.takeIf { captures.names.matches(it) } ?: return
        withContext(dispatchers.io) { File(folder, name).delete() }
    }

    override suspend fun afterLogout(reason: SignOutReason) {
        withContext(dispatchers.io) { folder.deleteRecursively() }
    }
}
