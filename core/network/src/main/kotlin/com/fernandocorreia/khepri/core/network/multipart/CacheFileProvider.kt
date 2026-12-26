package com.fernandocorreia.khepri.core.network.multipart

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File
import java.io.FileNotFoundException

/** One folder of the app's cache whose files, named as [names] says, another app may be given the address of. */
internal class CacheFolder(
    private val folder: String,
    val names: Regex,
    val type: String,
    val isReadOnly: Boolean,
) {
    fun file(context: Context): File = File(context.cacheDir, folder)

    fun authority(context: Context): String = "${context.packageName}.$folder"

    fun address(context: Context, name: String): String = "content://${authority(context)}/$name"
}

/**
 * Hands out the files of a [CacheFolder], which is all `FileProvider` would be used for (it needs `androidx.core`, not
 * a dependency). Not exported: another app reaches a file only through the grant that comes with the intent, and only
 * one with a name this app gives.
 */
public abstract class CacheFileProvider internal constructor(private val folder: CacheFolder) : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (folder.isReadOnly && mode != "r") throw SecurityException("Read only: $uri")
        val file = file(uri) ?: throw FileNotFoundException("No file at $uri")
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.parseMode(mode))
    }

    override fun getType(uri: Uri): String = folder.type

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? {
        val file = file(uri) ?: return null
        val facts = mapOf<String, Any>(OpenableColumns.DISPLAY_NAME to file.name, OpenableColumns.SIZE to file.length())
        val columns = projection ?: facts.keys.toTypedArray()
        return MatrixCursor(columns).apply { addRow(columns.map(facts::get)) }
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?): Int = 0

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    private fun file(uri: Uri): File? {
        val name = uri.pathSegments.singleOrNull()?.takeIf { folder.names.matches(it) } ?: return null
        return context?.let { File(folder.file(it), name) }?.takeIf { it.isFile }
    }
}

/** Lets the camera app write one photo into this app's cache. */
public class CapturedPhotoProvider : CacheFileProvider(Captures) {
    internal companion object {
        val Captures = CacheFolder("captures", Regex("capture-[0-9a-f-]+\\.jpg"), "image/jpeg", isReadOnly = false)
    }
}

/** Lets the app a picture is shared to read it, and nothing more whatever the intent grants. */
public class SharedPictureProvider : CacheFileProvider(Shares) {
    internal companion object {
        val Shares = CacheFolder("shares", Regex("khepri-[0-9a-f-]+\\.png"), "image/png", isReadOnly = true)
    }
}
