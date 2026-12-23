package com.fernandocorreia.khepri.core.common

/** Where the camera app writes a photo for this app: one file each, in the app's own cache. */
public interface PhotoCaptures {
    /** A new `content://` address the camera app can be given to write to; null when the cache takes no file. */
    public suspend fun create(): String?

    /** Deletes what is at [uri], taken or not. */
    public suspend fun discard(uri: String)
}
