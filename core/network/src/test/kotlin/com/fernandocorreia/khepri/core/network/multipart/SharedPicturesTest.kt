package com.fernandocorreia.khepri.core.network.multipart

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.common.SignedInState
import java.io.File
import java.io.FileNotFoundException
import java.time.Clock
import java.time.Duration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** A shared picture is read at its address, and nothing else in the app is. */
@RunWith(AndroidJUnit4::class)
class SharedPicturesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val dispatchers =
        object : DispatcherProvider {
            override val main = Dispatchers.Unconfined
            override val io = Dispatchers.Unconfined
            override val default = Dispatchers.Unconfined
        }
    private val signedIn =
        object : SignedInState {
            override val account = MutableStateFlow<String?>("u1")
        }
    private val pictures = CacheSharedPictures(context, dispatchers, Clock.systemUTC()) { signedIn }
    private val folder = SharedPictureProvider.Shares.file(context)

    private fun keep(text: String): Uri = Uri.parse(runBlocking { requireNotNull(pictures.keep(text.toByteArray())) })

    @Test
    fun `a picture is read at its address, and no other file is`() {
        val uri = keep("png")
        assertEquals("image/png", context.contentResolver.getType(uri))
        val read = requireNotNull(context.contentResolver.openInputStream(uri)).use { it.readBytes() }
        assertEquals("png", String(read))
        File(context.cacheDir, "secret.png").writeText("secret")
        File(folder, "secret.png").writeText("secret")
        listOf("..%2Fsecret.png", "../secret.png", "secret.png", "", "khepri-00.png").forEach { path ->
            assertThrows(path, FileNotFoundException::class.java) {
                SharedPictureProvider()
                    .also { it.attachInfo(context, null) }
                    .openFile(Uri.parse("content://${uri.authority}/$path"), "r")
            }
        }
    }

    @Test
    fun `it is only ever read, and says what it is asked of itself`() {
        val uri = keep("png")
        listOf("w", "rw", "rwt", "wa").forEach { mode ->
            assertThrows(mode, SecurityException::class.java) {
                context.contentResolver.openFileDescriptor(uri, mode)
            }
        }
        val asked = arrayOf(OpenableColumns.SIZE, "_data")
        requireNotNull(context.contentResolver.query(uri, asked, null, null, null)).use {
            it.moveToFirst()
            assertEquals(asked.toList(), it.columnNames.toList())
            assertEquals(3, it.getInt(0))
            assertTrue(it.isNull(1))
        }
    }

    @Test
    fun `once signed out, nothing is written`() {
        signedIn.account.value = null
        assertNull(runBlocking { pictures.keep("png".toByteArray()) })
        assertFalse(folder.exists())
    }

    @Test
    fun `a picture stays a day, and sign-out takes them all`() = runBlocking {
        val old = File(folder, requireNotNull(keep("old").lastPathSegment))
        old.setLastModified(System.currentTimeMillis() - Duration.ofHours(23).toMillis())
        pictures.sweep()
        assertTrue(old.exists())
        old.setLastModified(System.currentTimeMillis() - Duration.ofHours(25).toMillis())
        val next = keep("next")
        assertEquals(listOf(next.lastPathSegment), folder.list()?.toList())
        pictures.afterLogout(SignOutReason.Explicit)
        assertFalse(folder.exists())
    }
}
