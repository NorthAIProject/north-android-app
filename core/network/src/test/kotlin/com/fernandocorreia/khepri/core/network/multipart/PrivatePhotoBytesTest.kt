package com.fernandocorreia.khepri.core.network.multipart

import com.fernandocorreia.khepri.core.common.DispatcherProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import okio.Buffer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class PrivatePhotoBytesTest {
    private val server = MockWebServer().apply { start() }
    private val dispatchers =
        object : DispatcherProvider {
            override val main = Dispatchers.Unconfined
            override val io = Dispatchers.Unconfined
            override val default = Dispatchers.Unconfined
        }
    private val photos = PrivatePhotoBytes(OkHttpClient(), dispatchers)
    private val photo = byteArrayOf(1, 2, 3)

    @AfterEach fun stop() = server.close()

    private fun answer(code: Int, bytes: ByteArray) =
        server.enqueue(MockResponse.Builder().code(code).body(Buffer().write(bytes)).build())

    private fun link() = server.url("/front.jpg?sig=x").toString()

    @Test
    fun `a signed link is read as it is, and asked not to be stored`() = runTest {
        answer(200, photo)
        assertArrayEquals(photo, photos.read(link()))
        val request = server.takeRequest()
        assertEquals("/front.jpg?sig=x", request.target)
        assertEquals("no-store", request.headers["Cache-Control"])
    }

    @Test
    fun `a link that ran out, one larger than any photo and one that is not an address are no photo`() = runTest {
        answer(403, photo)
        assertNull(photos.read(link()))
        answer(200, ByteArray(8 * 1024 * 1024 + 1))
        assertNull(photos.read(link()))
        // Nor when the store does not say how large it is.
        val endless = Buffer().write(ByteArray(8 * 1024 * 1024 + 1))
        server.enqueue(MockResponse.Builder().chunkedBody(endless, 64 * 1024).build())
        assertNull(photos.read(link()))
        assertNull(photos.read("nonsense"))
        assertNull(photos.read("file:///no such place"))
    }

    @Test
    fun `a photo of the form is read from its file, until it is gone`(@TempDir folder: File) = runTest {
        val file = File(folder, "front.jpg").apply { writeBytes(photo) }
        assertArrayEquals(photo, photos.read(file.toURI().toString()))
        file.delete()
        assertNull(photos.read(file.toURI().toString()))
    }
}
