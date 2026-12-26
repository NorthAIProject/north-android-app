package com.fernandocorreia.khepri.core.network.multipart

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.model.PickedFile
import java.io.File
import java.time.Clock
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

/** Photos go up as iOS sends them; anything unreadable is null, never a crash. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ContentPickedFilesTest {
    @get:Rule val folder = TemporaryFolder()

    private val dispatchers =
        object : DispatcherProvider {
            override val main = Dispatchers.Unconfined
            override val io = Dispatchers.Unconfined
            override val default = Dispatchers.Unconfined
        }
    private val files by lazy {
        ContentPickedFiles(
            ApplicationProvider.getApplicationContext<android.content.Context>().contentResolver,
            { folder.newFolder("photos") },
            dispatchers,
            Clock.systemUTC(),
        )
    }

    private fun picture(width: Int, height: Int, name: String = "IMG_0001.png"): Uri {
        val file = folder.newFile(name)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return Uri.fromFile(file)
    }

    @Test
    fun `a photo goes up as a JPEG no longer than 2400 px`() = runBlocking {
        val picked = requireNotNull(files.read(picture(4000, 3000).toString(), photo = true))
        assertEquals("photo.jpg", picked.name)
        assertEquals("image/jpeg", picked.mimeType)
        val path = requireNotNull(Uri.parse(picked.uri).path)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        assertEquals(2400, bounds.outWidth)
        assertEquals(1800, bounds.outHeight)
        assertEquals(File(path).length(), picked.size)
    }

    @Test
    fun `a small photo keeps its size`() = runBlocking {
        val picked = requireNotNull(files.read(picture(800, 600).toString(), photo = true))
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(requireNotNull(Uri.parse(picked.uri).path), bounds)
        assertEquals(800, bounds.outWidth)
    }

    @Test
    fun `a document keeps its name and bytes`() = runBlocking {
        val pdf = folder.newFile("dieta.pdf").apply { writeText("%PDF-1.7") }
        val picked = requireNotNull(files.read(Uri.fromFile(pdf).toString(), photo = false))
        assertEquals("dieta.pdf", picked.name)
        assertEquals(8L, picked.size)
        assertEquals(Uri.fromFile(pdf).toString(), picked.uri)
    }

    @Test
    fun `a file the picker cannot read says so`() = runBlocking {
        val broken = folder.newFile("broken.jpg").apply { writeText("not a picture") }
        assertNull(files.read(Uri.fromFile(broken).toString(), photo = true))
        assertNull(files.read(Uri.fromFile(File(folder.root, "gone.pdf")).toString(), photo = false))
    }

    @Test
    fun `an uploaded photo is deleted and a picked file never is`() = runBlocking {
        val photo = requireNotNull(files.read(picture(800, 600).toString(), photo = true))
        val pdf = folder.newFile("plan.pdf").apply { writeText("%PDF-1.7") }
        files.release(PickedFile(Uri.fromFile(pdf).toString(), "plan.pdf", "application/pdf", 8))
        files.release(photo)
        assertFalse(File(requireNotNull(Uri.parse(photo.uri).path)).exists())
        assertTrue(pdf.exists())
    }

    @Test
    fun `a sliver of an image keeps a pixel on its short side`() = runBlocking {
        val picked = requireNotNull(files.read(picture(10_000, 1).toString(), photo = true))
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(requireNotNull(Uri.parse(picked.uri).path), bounds)
        assertEquals(2400, bounds.outWidth)
        assertEquals(1, bounds.outHeight)
    }

    @Test
    fun `a new photo leaves one still uploading and clears one left by a dead process`() = runBlocking {
        val leftover = requireNotNull(files.read(picture(80, 60, "a.png").toString(), photo = true))
        val uploading = requireNotNull(files.read(picture(80, 60, "b.png").toString(), photo = true))
        val leftoverFile = File(requireNotNull(Uri.parse(leftover.uri).path))
        leftoverFile.setLastModified(System.currentTimeMillis() - ContentPickedFiles.LEFTOVER_MS - 1_000)
        requireNotNull(files.read(picture(80, 60, "c.png").toString(), photo = true))
        assertFalse(leftoverFile.exists())
        assertTrue(File(requireNotNull(Uri.parse(uploading.uri).path)).exists())
    }

    @Test
    fun `a form's photos are smaller, outlast an hour and go after a day`() = runBlocking {
        val form =
            ContentPickedFiles(
                ApplicationProvider.getApplicationContext<android.content.Context>().contentResolver,
                { File(folder.root, "form") },
                dispatchers,
                Clock.systemUTC(),
                longestSide = 1600,
                leftoverMs = 24 * ContentPickedFiles.LEFTOVER_MS,
            )
        val held = File(requireNotNull(Uri.parse(form.read(picture(4000, 3000, "a.png").toString(), true)?.uri).path))
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(held.path, bounds)
        assertEquals(1600, bounds.outWidth)
        held.setLastModified(System.currentTimeMillis() - 2 * ContentPickedFiles.LEFTOVER_MS)
        requireNotNull(form.read(picture(80, 60, "b.png").toString(), photo = true))
        form.sweep()
        assertTrue(held.exists())
        held.setLastModified(System.currentTimeMillis() - 25 * ContentPickedFiles.LEFTOVER_MS)
        form.sweep()
        assertFalse(held.exists())
    }

    @Test
    fun `sign-out deletes a photo prepared for the last account`() = runBlocking {
        val photo = requireNotNull(files.read(picture(800, 600).toString(), photo = true))
        files.afterLogout(SignOutReason.Explicit)
        assertFalse(File(requireNotNull(Uri.parse(photo.uri).path)).exists())
    }
}
