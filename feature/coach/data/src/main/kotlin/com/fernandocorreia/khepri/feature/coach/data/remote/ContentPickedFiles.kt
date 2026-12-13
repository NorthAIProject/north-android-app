package com.fernandocorreia.khepri.feature.coach.data.remote

import android.annotation.SuppressLint
import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.provider.OpenableColumns
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.feature.coach.domain.model.PickedFile
import com.fernandocorreia.khepri.feature.coach.domain.repository.PickedFiles
import java.io.File
import java.io.IOException
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.withContext

/**
 * Reads a picked `content://` file's name and size, and prepares a photo as iOS `ImportFile.jpeg` does: decoded
 * (rotation applied; HEIC and WebP read), the longest side at most [LONGEST_SIDE] px, JPEG at quality 85, written to
 * `photosIn` (one at a time: the previous one is deleted, the upload deletes its own, and sign-out empties it).
 */
internal class ContentPickedFiles(
    private val resolver: ContentResolver,
    photosIn: () -> File,
    private val dispatchers: DispatcherProvider,
) : PickedFiles, SignOutCleaner {
    /** Resolved on first use, on the IO dispatcher: `Context.cacheDir` touches the disk. */
    private val photos by lazy(photosIn)

    override suspend fun read(uri: String, photo: Boolean): PickedFile? =
        withContext(dispatchers.io) {
            try {
                @SuppressLint("UseKtx") // core-ktx is not in the catalog; a new dependency needs the owner.
                val source = Uri.parse(uri)
                val (name, size) = describe(source) ?: return@withContext null
                val type = resolver.getType(source).orEmpty()
                if (photo || type.startsWith("image/"))
                    jpeg(source, if (photo) "photo" else name.substringBeforeLast('.'))
                else PickedFile(uri, name, type, size)
            } catch (expected: IOException) {
                null
            } catch (expected: SecurityException) {
                // The picker's grant ended (the app was restarted) or the provider refused.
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

    private fun jpeg(source: Uri, name: String): PickedFile? {
        val bitmap =
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, source)) { decoder, info, _ ->
                // A hardware bitmap cannot be compressed.
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = max(info.size.width, info.size.height)
                if (longest > LONGEST_SIDE) {
                    val shrink = LONGEST_SIDE.toFloat() / longest
                    decoder.setTargetSize(
                        (info.size.width * shrink).roundToInt(),
                        (info.size.height * shrink).roundToInt(),
                    )
                }
            }
        photos.mkdirs()
        photos.listFiles()?.forEach { it.delete() }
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
    }
}
