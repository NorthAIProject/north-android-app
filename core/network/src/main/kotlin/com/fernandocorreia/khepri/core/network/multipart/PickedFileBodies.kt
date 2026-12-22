package com.fernandocorreia.khepri.core.network.multipart

import android.annotation.SuppressLint
import android.content.ContentResolver
import android.net.Uri
import com.fernandocorreia.khepri.core.model.PickedFile
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody

/** The bytes of a picked file, streamed as it is sent. */
public fun interface PickedFileBodies {
    public fun body(file: PickedFile, type: MediaType): RequestBody
}

public class ContentPickedFileBodies(private val resolver: ContentResolver) : PickedFileBodies {
    // core-ktx is not a dependency; Uri.parse is what its toUri() calls.
    @SuppressLint("UseKtx")
    override fun body(file: PickedFile, type: MediaType): RequestBody =
        UriRequestBody(resolver, Uri.parse(file.uri), type)
}

/** [file] as the part named [field] of an upload, under the name and type the server reads it by. */
public fun PickedFileBodies.part(field: String, file: PickedFile): MultipartBody.Part {
    val type = uploadType(file.name, file.mimeType)
    return MultipartBody.Part.createFormData(field, uploadName(file.name, type), body(file, type))
}

/**
 * The type a file goes up under: by its extension first, as iOS (the server types a document by its extension too),
 * then what the picker reported, then `application/octet-stream`.
 */
internal fun uploadType(name: String, reported: String): MediaType {
    val byExtension = name.substringAfterLast('.', "").lowercase().let(TYPES::get)
    val picked = reported.takeIf { it.isNotBlank() && it != OCTET_STREAM }
    return (byExtension ?: picked?.takeIf { runCatching { it.toMediaType() }.isSuccess } ?: OCTET_STREAM).toMediaType()
}

/**
 * The name a file goes up under: its own, with the extension for [type] added when it has none the server knows. The
 * server takes a document by its name's extension alone (a photo by its bytes), and a picker may report a name without
 * one.
 */
internal fun uploadName(name: String, type: MediaType): String {
    if (name.substringAfterLast('.', "").lowercase() in TYPES) return name
    val extension = TYPES.entries.firstOrNull { it.value == "${type.type}/${type.subtype}" }?.key
    return if (extension == null) name else "$name.$extension"
}

private const val OCTET_STREAM = "application/octet-stream"

/** The server's documents (`media.allowedFileTypes`) and the photos it reads. */
private val TYPES =
    mapOf(
        "pdf" to "application/pdf",
        "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        // Not read by the server; it answers how to convert one, which it can only do when it knows it.
        "xls" to "application/vnd.ms-excel",
        "csv" to "text/csv",
        "tsv" to "text/tab-separated-values",
        "txt" to "text/plain",
        "md" to "text/markdown",
        "json" to "application/json",
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "png" to "image/png",
        "gif" to "image/gif",
        "webp" to "image/webp",
        "heic" to "image/heic",
        "heif" to "image/heif",
    )
