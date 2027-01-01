package com.fernandocorreia.khepri.feature.progress.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.feature.progress.data.photo.MaskedPhotoCopies
import com.fernandocorreia.khepri.feature.progress.data.photo.PhoneFaceFinder
import com.fernandocorreia.khepri.feature.progress.data.photo.PhotoDecoder
import com.fernandocorreia.khepri.feature.progress.domain.model.FaceBounds
import com.fernandocorreia.khepri.feature.progress.domain.model.FaceBox
import com.fernandocorreia.khepri.feature.progress.domain.photo.CopySize
import com.fernandocorreia.khepri.feature.progress.domain.photo.MaskedPhoto
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/** The copies are looked at as the server would see them: by their own pixels. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PhotoCopiesTest {
    @get:Rule val folder = TemporaryFolder()

    private val dispatchers =
        object : DispatcherProvider {
            override val main = Dispatchers.Unconfined
            override val io = Dispatchers.Unconfined
            override val default = Dispatchers.Unconfined
        }
    private val decoder = PhotoDecoder(ApplicationProvider.getApplicationContext())
    private val copies = MaskedPhotoCopies(decoder, dispatchers)

    /** A white photo with a face drawn on it: black and red stripes, none wider than a tenth of the face. */
    private fun photo(width: Int = 1200, height: Int = 1600): PickedFile {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val face = face(width, height)
        val stripe = face.width / STRIPES
        repeat(STRIPES) {
            val paint = Paint().apply { color = if (it % 2 == 0) Color.BLACK else Color.RED }
            val left = face.left + it * stripe
            canvas.drawRect(
                left.toFloat(),
                face.top.toFloat(),
                (left + stripe).toFloat(),
                face.bottom.toFloat(),
                paint,
            )
        }
        val file = folder.newFile("photo-${System.nanoTime()}.jpg")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        return PickedFile(Uri.fromFile(file).toString(), "photo.jpg", "image/jpeg", file.length())
    }

    private fun face(width: Int, height: Int) = FaceBounds(width * 0.4, height * 0.1, width * 0.6, height * 0.25)

    private fun pixels(bytes: ByteArray): Bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)

    private fun Bitmap.at(x: Double, y: Double) = getPixel((x * width).toInt(), (y * height).toInt())

    /** How much the colour changes along a line across the face. */
    private fun Bitmap.changesAcrossFace(): Int {
        val reds = (0 until 100).map { Color.red(at(0.4 + it * 0.002, 0.17)) }
        return reds.zipWithNext().count { (one, next) -> kotlin.math.abs(one - next) > 100 }
    }

    @Test
    fun `the face is not in a copy, and the rest of the photo is`() = runBlocking {
        val photo = photo()
        val box = FaceBox(0.4, 0.1, 0.2, 0.15)
        for (size in CopySize.entries) {
            val shown = pixels(requireNotNull(copies.copy(MaskedPhoto(photo, hidden = null), size)).bytes)
            assertTrue("drawn badly", shown.changesAcrossFace() >= 8)
            val hidden = pixels(requireNotNull(copies.copy(MaskedPhoto(photo, box), size)).bytes)
            assertEquals(0, hidden.changesAcrossFace())
            assertTrue(Color.red(hidden.at(0.5, 0.17)) < 200)
            assertTrue(Color.red(hidden.at(0.5, 0.8)) > 240)
            assertTrue(Color.green(hidden.at(0.1, 0.17)) > 240)
        }
    }

    @Test
    fun `a copy is as long as its use asks for, and never made larger`() = runBlocking {
        val photo = MaskedPhoto(photo(), null)
        val read = pixels(requireNotNull(copies.copy(photo, CopySize.Read)).bytes)
        assertEquals(768 to 1024, read.width to read.height)
        val kept = pixels(requireNotNull(copies.copy(photo, CopySize.Keep)).bytes)
        assertEquals(1200 to 1600, kept.width to kept.height)
        val small = pixels(requireNotNull(copies.copy(MaskedPhoto(photo(300, 400), null), CopySize.Keep)).bytes)
        assertEquals(300 to 400, small.width to small.height)
    }

    @Test
    fun `a photo that is gone or no picture makes no copy`() = runBlocking {
        val gone = PickedFile(Uri.fromFile(File(folder.root, "gone.jpg")).toString(), "photo.jpg", "image/jpeg", 1)
        assertNull(copies.copy(MaskedPhoto(gone, null), CopySize.Keep))
        val words = folder.newFile("words.jpg").apply { writeText("not a picture") }
        val broken = gone.copy(uri = Uri.fromFile(words).toString())
        assertNull(copies.copy(MaskedPhoto(broken, null), CopySize.Keep))
    }

    @Test
    fun `copying leaves nothing on the phone`() = runBlocking {
        val photo = photo()
        val before = folder.root.walk().toSet()
        val cache = ApplicationProvider.getApplicationContext<android.content.Context>().cacheDir
        val cached = cache.walk().toSet()
        copies.copy(MaskedPhoto(photo, FaceBox(0.4, 0.1, 0.2, 0.2)), CopySize.Keep)
        assertEquals(before, folder.root.walk().toSet())
        assertEquals(cached, cache.walk().toSet())
    }

    @Test
    fun `a face that is found is covered with room, and one that is not gets a guess that says so`() = runBlocking {
        val photo = photo()
        val found = PhoneFaceFinder(decoder, { listOf(face(it.width, it.height)) }, dispatchers).find(photo)
        assertTrue(found.isFound)
        assertTrue(found.box.x < 0.4 && found.box.x + found.box.width > 0.6)
        assertTrue(found.box.y < 0.1 && found.box.y + found.box.height > 0.25)
        val guessed = PhoneFaceFinder(decoder, { emptyList() }, dispatchers).find(photo)
        assertFalse(guessed.isFound)
        assertEquals(FaceBox.guess(1200, 1600), guessed.box)
    }

    private companion object {
        const val STRIPES = 10
    }
}
