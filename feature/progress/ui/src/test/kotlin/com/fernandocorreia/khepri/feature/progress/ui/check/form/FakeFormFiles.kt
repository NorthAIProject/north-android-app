package com.fernandocorreia.khepri.feature.progress.ui.check.form

import com.fernandocorreia.khepri.core.common.PhotoCaptures
import com.fernandocorreia.khepri.core.common.PickedFiles
import com.fernandocorreia.khepri.core.model.PickedFile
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
