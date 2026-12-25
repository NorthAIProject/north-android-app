package com.fernandocorreia.khepri.feature.progress.ui.check

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.common.PhotoBytes
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/** A photo is decoded no larger than it is drawn; what cannot be shown is null, never a crash. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DecodedPhotoFramesTest {
    private var bytes: ByteArray? = null
    private val frames =
        DecodedPhotoFrames(
            object : PhotoBytes {
                override suspend fun read(address: String) = bytes
            },
            object : DispatcherProvider {
                override val main = Dispatchers.Unconfined
                override val io = Dispatchers.Unconfined
                override val default = Dispatchers.Unconfined
            },
        )

    private fun photo(width: Int, height: Int) =
        ByteArrayOutputStream().use {
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 85, it)
            it.toByteArray()
        }

    private fun size(size: FrameSize = FrameSize.Thumbnail) = runBlocking {
        frames.frame("https://photos.test/front.jpg", size)?.let { it.width to it.height }
    }

    @Test
    fun `a photo still fills its frame, upright or on its side`() {
        bytes = photo(1200, 1600)
        assertEquals(240 to 320, size())
        assertEquals(480 to 640, size(FrameSize.Form))
        bytes = photo(1600, 1200)
        assertEquals(427 to 320, size())
    }

    @Test
    fun `a small photo stays as it is`() {
        bytes = photo(90, 120)
        assertEquals(90 to 120, size())
    }

    @Test
    fun `no photo and no picture show nothing`() {
        assertNull(size())
        bytes = byteArrayOf(1, 2, 3)
        assertNull(size())
    }
}
