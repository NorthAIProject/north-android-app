package com.fernandocorreia.khepri.core.common

import com.fernandocorreia.khepri.core.model.PickedFile

/** Reads what the person picked, off the main thread. */
public interface PickedFiles {
    /**
     * The file at [uri] ready to upload, or null when it cannot be read. A photo ([photo], or any image picked as a
     * file) is prepared as iOS sends one: a JPEG at most 2400 px on its longest side, so its original size never
     * matters.
     */
    public suspend fun read(uri: String, photo: Boolean): PickedFile?

    /** Deletes [file] if [read] prepared it; a file the person picked is never touched. */
    public suspend fun release(file: PickedFile)
}
