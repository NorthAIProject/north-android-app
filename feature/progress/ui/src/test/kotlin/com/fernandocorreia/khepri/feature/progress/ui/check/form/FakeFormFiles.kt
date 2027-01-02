package com.fernandocorreia.khepri.feature.progress.ui.check.form

import com.fernandocorreia.khepri.core.common.PhotoCaptures
import com.fernandocorreia.khepri.core.common.PickedFiles
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.feature.progress.domain.model.FaceBox
import com.fernandocorreia.khepri.feature.progress.domain.photo.CopySize
import com.fernandocorreia.khepri.feature.progress.domain.photo.FaceFinder
import com.fernandocorreia.khepri.feature.progress.domain.photo.FacePlace
import com.fernandocorreia.khepri.feature.progress.domain.photo.MaskedPhoto
import com.fernandocorreia.khepri.feature.progress.domain.photo.PhotoCopies
import com.fernandocorreia.khepri.feature.progress.domain.photo.PhotoCopy
import kotlinx.coroutines.CompletableDeferred

/**
 * Prepares a photo at `x` as `file:///x`; [here] are the files there are now. One with a gate is written at once and
 * answered when it opens, as a real one is when the form closes just then.
 */
class FakeFormFiles : PickedFiles {
    val here = mutableSetOf<String>()
    val unreadable = mutableSetOf<String>()
    val gates = mutableMapOf<String, CompletableDeferred<Unit>>()

    override suspend fun read(uri: String, photo: Boolean): PickedFile? {
        if (uri in unreadable) return null
        val made = "file:///$uri"
        here += made
        gates[uri]?.await()
        return PickedFile(made, "photo.jpg", "image/jpeg", 1)
    }

    override suspend fun release(file: PickedFile) {
        here -= file.uri
    }
}

/** Gives out `capture-1`, `capture-2` and so on until [isFull]. */
class FakeCaptures : PhotoCaptures {
    val here = mutableSetOf<String>()
    var isFull = false
    private var made = 0

    override suspend fun create(): String? = if (isFull) null else "capture-${++made}".also { here += it }

    override suspend fun discard(uri: String) {
        here -= uri
    }
}

/** A copy is the words of what it was made of: the file, where its face is hidden, and what it is for. */
class FakeCopies : PhotoCopies {
    val unreadable = mutableSetOf<String>()

    override suspend fun copy(photo: MaskedPhoto, size: CopySize): PhotoCopy? =
        if (photo.file.uri in unreadable) null else PhotoCopy(textOf(photo, size).encodeToByteArray())

    companion object {
        fun textOf(photo: MaskedPhoto, size: CopySize): String =
            "${photo.file.uri} ${photo.hidden?.let { "hidden at ${it.x} ${it.y}" } ?: "bare"} $size"
    }
}

/** Finds a face in every photo but the [faceless] ones, once its gate, if any, opens. [asked] are all it looked at. */
class FakeFaces : FaceFinder {
    val faceless = mutableSetOf<String>()
    val gates = mutableMapOf<String, CompletableDeferred<Unit>>()
    val asked = mutableListOf<String>()

    override suspend fun find(photo: PickedFile): FacePlace {
        asked += photo.uri
        gates[photo.uri]?.await()
        return if (photo.uri in faceless) FacePlace(GUESS, isFound = false) else FacePlace(FACE, isFound = true)
    }

    companion object {
        val FACE = FaceBox(0.25, 0.125, 0.25, 0.25)
        val GUESS = FaceBox(0.5, 0.0, 0.25, 0.25)
    }
}
