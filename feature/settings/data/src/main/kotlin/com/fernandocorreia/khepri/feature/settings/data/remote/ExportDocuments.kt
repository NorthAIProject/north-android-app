package com.fernandocorreia.khepri.feature.settings.data.remote

import android.annotation.SuppressLint
import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.io.OutputStream
import javax.inject.Inject

/** The document the person picked for their export, by its content URI. */
internal interface ExportDocuments {
    /** False when it holds something, or when its provider does not say. */
    fun isEmpty(uri: String): Boolean

    /** Empty, whatever the document held. Throws [IOException] when it cannot be written. */
    fun open(uri: String): OutputStream

    /** Best effort: a provider may not allow it. */
    fun delete(uri: String)
}

@SuppressLint("UseKtx") // core-ktx is not in the catalog; a new dependency needs the owner.
internal class ContentExportDocuments @Inject constructor(@ApplicationContext context: Context) : ExportDocuments {
    private val resolver: ContentResolver = context.contentResolver

    override fun isEmpty(uri: String): Boolean =
        try {
            resolver.query(Uri.parse(uri), arrayOf(OpenableColumns.SIZE), null, null, null)?.use {
                it.moveToFirst() && !it.isNull(0) && it.getLong(0) == 0L
            } ?: false
        } catch (@Suppress("TooGenericExceptionCaught") expected: RuntimeException) {
            false
        }

    override fun open(uri: String): OutputStream =
        try {
            resolver.openOutputStream(Uri.parse(uri), "wt") ?: throw IOException("no provider for the document")
        } catch (@Suppress("TooGenericExceptionCaught") e: RuntimeException) {
            // The picker's grant ended, or the provider, another app's code, threw something of its own.
            throw IOException(e)
        }

    override fun delete(uri: String) {
        try {
            DocumentsContract.deleteDocument(resolver, Uri.parse(uri))
        } catch (expected: IOException) {
            // Gone already.
        } catch (@Suppress("TooGenericExceptionCaught") expected: RuntimeException) {
            // Not a document this app may delete, or its provider deletes nothing.
        }
    }
}
