package com.fernandocorreia.khepri.core.network.multipart

/**
 * The photos this app wrote to its cache for an upload and a process that ended never let go. Cleared at launch, so a
 * photo of a body does not wait for the next one to be picked.
 */
public class PhotoLeftovers
internal constructor(
    private val picked: List<ContentPickedFiles>,
    private val captures: ContentPhotoCaptures,
) {
    public suspend fun clear() {
        picked.forEach { it.sweep() }
        captures.sweep()
    }
}
