package com.fernandocorreia.khepri.core.common

/** Pictures made to be shared out of the app, each a file in the app's own cache. */
public fun interface SharedPictures {
    /**
     * Keeps [png] at a new `content://` address another app can be given to read; null when the cache takes no file.
     */
    public suspend fun keep(png: ByteArray): String?
}
