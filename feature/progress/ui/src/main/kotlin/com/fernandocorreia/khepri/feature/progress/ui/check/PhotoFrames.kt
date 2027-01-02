package com.fernandocorreia.khepri.feature.progress.ui.check

import android.graphics.ImageDecoder
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.common.PhotoBytes
import com.fernandocorreia.khepri.feature.progress.domain.photo.PhotoCopy
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.io.IOException
import java.nio.ByteBuffer
import javax.inject.Inject
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/** How large a photo is drawn at most, in pixels. */
@Suppress("MagicNumber") // The frames of the page and of the form, at four pixels a dp, and one as wide as the phone.
enum class FrameSize(val width: Int, val height: Int) {
    Thumbnail(240, 320),
    Form(480, 640),
    Preview(1080, 1440),
}

interface PhotoFrames {
    /** The photo at [address], decoded large enough to fill [size]; null when it cannot be shown. */
    suspend fun frame(address: String, size: FrameSize): ImageBitmap?

    /** A copy about to be sent, as whoever gets it will see it. */
    suspend fun frame(copy: PhotoCopy): ImageBitmap?
}

internal class DecodedPhotoFrames
@Inject
constructor(private val photos: PhotoBytes, private val dispatchers: DispatcherProvider) : PhotoFrames {
    /** Photos held whole at a time, while they are read and decoded. */
    private val room = Semaphore(AT_ONCE)

    override suspend fun frame(address: String, size: FrameSize): ImageBitmap? = room.withPermit {
        photos.read(address)?.let { bytes -> withContext(dispatchers.default) { decode(bytes, size) } }
    }

    override suspend fun frame(copy: PhotoCopy): ImageBitmap? = room.withPermit {
        withContext(dispatchers.default) { decode(copy.bytes, FrameSize.Preview) }
    }

    /** `ImageDecoder` turns a photo the way it was held, which a photo sent by another app may leave to do. */
    private fun decode(bytes: ByteArray, size: FrameSize): ImageBitmap? =
        try {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) { decoder, info, _ ->
                    val fill = max(size.width.toFloat() / info.size.width, size.height.toFloat() / info.size.height)
                    if (fill < 1) {
                        decoder.setTargetSize(
                            (info.size.width * fill).roundToInt().coerceAtLeast(1),
                            (info.size.height * fill).roundToInt().coerceAtLeast(1),
                        )
                    }
                }
                .asImageBitmap()
        } catch (expected: IOException) {
            // Not a picture this phone can read.
            null
        }

    private companion object {
        const val AT_ONCE = 3
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class PhotoFramesModule {
    @Binds abstract fun frames(frames: DecodedPhotoFrames): PhotoFrames
}
