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

/**
 * Lets the camera app write one photo into this app's cache, which is all `FileProvider` would be used for (it needs
 * `androidx.core`, not a dependency). Not exported: another app reaches a file only through the grant that comes with
 * the intent, and only a file [ContentPhotoCaptures] made ([NAME]) in the captures folder.
 */
public class CapturedPhotoProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val file = captured(uri) ?: throw FileNotFoundException("No capture at $uri")
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.parseMode(mode))
    }

    override fun getType(uri: Uri): String = "image/jpeg"

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? {
        val file = captured(uri) ?: return null
        return MatrixCursor(arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)).apply {
            addRow(arrayOf<Any>(file.name, file.length()))
        }
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?): Int = 0

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    private fun captured(uri: Uri): File? {
        val name = uri.pathSegments.singleOrNull()?.takeIf { NAME.matches(it) } ?: return null
        return context?.let { File(folder(it), name) }?.takeIf { it.isFile }
    }

    internal companion object {
        val NAME = Regex("capture-[0-9a-f-]+\\.jpg")

        fun folder(context: Context): File = File(context.cacheDir, "captures")

        fun authority(context: Context): String = "${context.packageName}.captures"
    }
}
