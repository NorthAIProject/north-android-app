package com.fernandocorreia.khepri.feature.progress.data.photo

import android.graphics.Bitmap
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.feature.progress.domain.model.FaceBox
import com.fernandocorreia.khepri.feature.progress.domain.model.hideFace
import com.fernandocorreia.khepri.feature.progress.domain.photo.CopySize
import com.fernandocorreia.khepri.feature.progress.domain.photo.MaskedPhoto
import com.fernandocorreia.khepri.feature.progress.domain.photo.PhotoCopies
import com.fernandocorreia.khepri.feature.progress.domain.photo.PhotoCopy
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import kotlinx.coroutines.withContext

/**
 * Draws the photo again with its face hidden: what was under the box is not in the copy at all, and neither is where
 * and when the photo was taken. Nothing is written to the phone.
 */
internal class MaskedPhotoCopies
@Inject
constructor(private val decoder: PhotoDecoder, private val dispatchers: DispatcherProvider) : PhotoCopies {
    override suspend fun copy(photo: MaskedPhoto, size: CopySize): PhotoCopy? =
        withContext(dispatchers.io) {
            decoder.decode(photo.file, size.longestSide)?.let { bitmap ->
                photo.hidden?.let { bitmap.hide(it) }
                jpeg(bitmap).also { bitmap.recycle() }
            }
        }

    private fun Bitmap.hide(box: FaceBox) {
        val pixels = IntArray(width * height)
        getPixels(pixels, 0, width, 0, 0, width, height)
        hideFace(pixels, width, height, box)
        setPixels(pixels, 0, width, 0, 0, width, height)
    }

    /** As good as fits: the server refuses a larger photo. */
    private fun jpeg(bitmap: Bitmap): PhotoCopy? =
        QUALITIES.asSequence()
            .map { quality ->
                val bytes = ByteArrayOutputStream()
                if (bitmap.compress(Bitmap.CompressFormat.JPEG, quality, bytes)) bytes.toByteArray() else null
            }
            .firstOrNull { it != null && it.size <= MOST_BYTES }
            ?.let(::PhotoCopy)

    private companion object {
        val QUALITIES = listOf(85, 70, 55, 40)
        const val MOST_BYTES = 3_500_000
    }
}
