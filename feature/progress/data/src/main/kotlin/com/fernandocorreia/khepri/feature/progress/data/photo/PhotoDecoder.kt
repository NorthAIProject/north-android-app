package com.fernandocorreia.khepri.feature.progress.data.photo

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import com.fernandocorreia.khepri.core.model.PickedFile
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import kotlin.math.max
import kotlin.math.roundToInt

/** Opens a chosen photo upright and at a given size, in memory. It writes nothing. */
internal class PhotoDecoder @Inject constructor(@param:ApplicationContext private val context: Context) {
    /** At most [longestSide] pixels long; null when the photo is gone or is no picture. */
    fun decode(photo: PickedFile, longestSide: Int): Bitmap? =
        try {
            @SuppressLint("UseKtx") // core-ktx is not in the catalog; a new dependency needs the owner.
            val source = ImageDecoder.createSource(context.contentResolver, Uri.parse(photo.uri))
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                // Its pixels are read and written, which a hardware bitmap does not allow.
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = true
                val shrink = longestSide.toFloat() / max(info.size.width, info.size.height)
                if (shrink < 1) {
                    decoder.setTargetSize(
                        (info.size.width * shrink).roundToInt().coerceAtLeast(1),
                        (info.size.height * shrink).roundToInt().coerceAtLeast(1),
                    )
                }
            }
        } catch (expected: IOException) {
            null
        } catch (expected: SecurityException) {
            null
        }
}
