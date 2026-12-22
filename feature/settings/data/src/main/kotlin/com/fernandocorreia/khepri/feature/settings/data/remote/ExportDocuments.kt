package com.fernandocorreia.khepri.feature.settings.data.remote

import android.annotation.SuppressLint
import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.io.OutputStream
import javax.inject.Inject

/** The document the person picked for their export, by its content URI. */
internal interface ExportDocuments {
    /** Empty, whatever the document held. Throws [IOException] when it cannot be written. */
    fun open(uri: String): OutputStream

    /** Best effort: a provider may not allow it. */
    fun delete(uri: String)
}

@SuppressLint("UseKtx") // core-ktx is not in the catalog; a new dependency needs the owner.
internal class ContentExportDocuments @Inject constructor(@ApplicationContext context: Context) : ExportDocuments {
    private val resolver: ContentResolver = context.contentResolver

    override fun open(uri: String): OutputStream =
        try {
            resolver.openOutputStream(Uri.parse(uri), "wt") ?: throw IOException("no provider for the document")
        } catch (e: SecurityException) {
            // The picker's grant ended, or the provider refused.
            throw IOException(e)
        } catch (e: IllegalArgumentException) {
            throw IOException(e)
        }

    override fun delete(uri: String) {
        try {
            DocumentsContract.deleteDocument(resolver, Uri.parse(uri))
        } catch (expected: IOException) {
            // Gone already.
        } catch (expected: SecurityException) {
            // Not a document this app may delete.
        } catch (expected: IllegalArgumentException) {
            // Not a document URI.
        } catch (expected: UnsupportedOperationException) {
            // The provider deletes nothing.
        }
    }
}
