package com.fernandocorreia.khepri.core.network.multipart

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.common.SignOutReason
import java.io.File
import java.io.FileNotFoundException
import java.time.Clock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The camera writes to the address it is given and to nothing else in the app. */
@RunWith(AndroidJUnit4::class)
class CapturedPhotoTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val dispatchers =
        object : DispatcherProvider {
            override val main = Dispatchers.Unconfined
            override val io = Dispatchers.Unconfined
            override val default = Dispatchers.Unconfined
        }
    private val captures = ContentPhotoCaptures(context, dispatchers, Clock.systemUTC())
    private val folder = CapturedPhotoProvider.Captures.file(context)

    private fun capture(): Uri = Uri.parse(runBlocking { requireNotNull(captures.create()) })

    @Test
    fun `what the camera writes is read back from the same address`() {
        val uri = capture()
        requireNotNull(context.contentResolver.openOutputStream(uri)).use { it.write("jpeg".toByteArray()) }
        val read = requireNotNull(context.contentResolver.openInputStream(uri)).use { it.readBytes() }
        assertEquals("jpeg", String(read))
        assertEquals("image/jpeg", context.contentResolver.getType(uri))
        requireNotNull(context.contentResolver.query(uri, null, null, null, null)).use {
            assertTrue(it.moveToFirst())
            assertEquals(4L, it.getLong(it.getColumnIndexOrThrow(OpenableColumns.SIZE)))
        }
    }

    @Test
    fun `no other file of the app opens`() {
        val authority = capture().authority
        File(context.cacheDir, "secret.jpg").writeText("secret")
        File(folder, "notes.txt").writeText("not a capture")
        listOf("..%2Fsecret.jpg", "../secret.jpg", "notes.txt", "", "capture-00.jpg").forEach { path ->
            assertThrows(path, FileNotFoundException::class.java) {
                CapturedPhotoProvider()
                    .also { it.attachInfo(context, null) }
                    .openFile(Uri.parse("content://$authority/$path"), "r")
            }
        }
    }

    @Test
    fun `a discarded capture is gone, and sign-out takes the rest`() = runBlocking {
        val read = capture()
        val left = capture()
        captures.discard(read.toString())
        assertEquals(listOf(left.lastPathSegment), folder.list()?.toList())
        captures.discard("content://elsewhere/..%2Fsecret.jpg")
        captures.afterLogout(SignOutReason.Explicit)
        assertFalse(folder.exists())
    }

    @Test
    fun `a capture left by a dead process goes with the next`() {
        val old = File(folder, requireNotNull(capture().lastPathSegment))
        old.setLastModified(System.currentTimeMillis() - ContentPickedFiles.LEFTOVER_MS - 1_000)
        val next = capture()
        assertEquals(listOf(next.lastPathSegment), folder.list()?.toList())
    }
}
