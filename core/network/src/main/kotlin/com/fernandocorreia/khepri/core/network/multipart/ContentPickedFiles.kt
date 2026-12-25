package com.fernandocorreia.khepri.core.network.multipart

import android.annotation.SuppressLint
import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.provider.OpenableColumns
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.common.PickedFiles
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.model.PickedFile
import java.io.File
import java.io.IOException
import java.time.Clock
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.withContext

/**
 * Reads a picked `content://` file's name and size, and prepares a photo as iOS `ImportFile.jpeg` does: decoded
 * (rotation applied; HEIC and WebP read), the longest side at most [longestSide] px, JPEG at quality 85, written to
 * `photosIn`. The upload deletes its own, a photo left longer than [leftoverMs] by a dead process goes at the next pick
 * or launch, and sign-out empties the folder.
 */
public class ContentPickedFiles(
    private val resolver: ContentResolver,
    photosIn: () -> File,
    private val dispatchers: DispatcherProvider,
    private val clock: Clock,
    private val longestSide: Int = LONGEST_SIDE,
    private val leftoverMs: Long = LEFTOVER_MS,
) : PickedFiles, SignOutCleaner {
    /** Resolved on first use, on the IO dispatcher: `Context.cacheDir` touches the disk. */
    private val photos by lazy(photosIn)

    override suspend fun read(uri: String, photo: Boolean): PickedFile? =
        withContext(dispatchers.io) {
            try {
                @SuppressLint("UseKtx") // core-ktx is not in the catalog; a new dependency needs the owner.
                val source = Uri.parse(uri)
                // A photo is named "photo" whatever its provider says, so it needs no name from it.
                val described = describe(source)
                val type = resolver.getType(source).orEmpty()
                when {
                    photo -> jpeg(source, "photo")
                    described == null -> null
                    type.startsWith("image/") -> jpeg(source, described.first.substringBeforeLast('.'))
                    else -> PickedFile(uri, described.first, type, described.second)
                }
            } catch (expected: IOException) {
                null
            } catch (expected: SecurityException) {
                // The picker's grant ended (the app was restarted) or the provider refused.
                null
            } catch (expected: IllegalArgumentException) {
                // A provider that refuses the query, or an image it cannot decode.
                null
            } catch (expected: UnsupportedOperationException) {
                null
            }
        }

    private fun describe(source: Uri): Pair<String, Long>? {
        if (source.scheme == ContentResolver.SCHEME_FILE) {
            val file = source.path?.let(::File)?.takeIf { it.isFile }
            return file?.let { it.name to it.length() }
        }
        val columns = arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        // By name: a provider may ignore the projection.
        return resolver.query(source, columns, null, null, null)?.use { row ->
            val nameAt = row.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeAt = row.getColumnIndex(OpenableColumns.SIZE)
            val first = row.moveToFirst()
            val name = (if (first && nameAt >= 0) row.getString(nameAt) else null) ?: source.lastPathSegment
            val size = if (first && sizeAt >= 0 && !row.isNull(sizeAt)) row.getLong(sizeAt) else UNKNOWN_SIZE
            name?.takeIf { first }?.let { it to size }
        }
    }

    override suspend fun release(file: PickedFile) {
        @SuppressLint("UseKtx") // core-ktx is not in the catalog; a new dependency needs the owner.
        val path = Uri.parse(file.uri).takeIf { it.scheme == ContentResolver.SCHEME_FILE }?.path ?: return
        withContext(dispatchers.io) { File(path).takeIf { it.parentFile == photos }?.delete() }
    }

    /** At sign-out: a photo prepared for the last account. */
    override suspend fun afterLogout(reason: SignOutReason) {
        withContext(dispatchers.io) { photos.deleteRecursively() }
    }

    /**
     * Each photo is let go after its upload; only one left by a process that died is old. A newer one may be another
     * pick still uploading.
     */
    internal suspend fun sweep() {
        withContext(dispatchers.io) { clearLeftovers() }
    }

    private fun clearLeftovers() = photos.deleteOlderThan(clock.millis() - leftoverMs)

    private fun jpeg(source: Uri, name: String): PickedFile? {
        val bitmap =
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, source)) { decoder, info, _ ->
                // A hardware bitmap cannot be compressed.
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = max(info.size.width, info.size.height)
                if (longest > longestSide) {
                    val shrink = longestSide.toFloat() / longest
                    // A sliver of an image (10000 x 1) keeps at least one pixel on its short side.
                    decoder.setTargetSize(
                        (info.size.width * shrink).roundToInt().coerceAtLeast(1),
                        (info.size.height * shrink).roundToInt().coerceAtLeast(1),
                    )
                }
            }
        photos.mkdirs()
        clearLeftovers()
        val file = File(photos, "photo-${System.nanoTime()}.jpg")
        val written = file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, QUALITY, it) }
        bitmap.recycle()
        if (!written) return null
        return PickedFile(Uri.fromFile(file).toString(), "$name.jpg", "image/jpeg", file.length())
    }

    internal companion object {
        const val LONGEST_SIDE = 2400
        const val QUALITY = 85
        const val UNKNOWN_SIZE = -1L
        const val LEFTOVER_MS = 60 * 60 * 1000L
    }
}

/** The files last written before [instant], in milliseconds. */
internal fun File.deleteOlderThan(instant: Long) {
    listFiles()?.filter { it.lastModified() < instant }?.forEach { it.delete() }
}
