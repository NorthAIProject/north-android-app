package com.fernandocorreia.khepri.core.common

/** Reads a photo to draw it. Photos of the person are private: nothing read here is kept, logged or written down. */
public interface PhotoBytes {
    /** The photo at [address], a signed `https` link or a `file` of this app's; null when it cannot be read. */
    public suspend fun read(address: String): ByteArray?
}
