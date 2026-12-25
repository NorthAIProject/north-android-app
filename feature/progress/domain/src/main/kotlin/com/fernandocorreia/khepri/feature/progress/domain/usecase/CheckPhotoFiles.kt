package com.fernandocorreia.khepri.feature.progress.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountScope
import com.fernandocorreia.khepri.core.common.FormPhotos
import com.fernandocorreia.khepri.core.common.PhotoCaptures
import com.fernandocorreia.khepri.core.common.PickedFiles
import com.fernandocorreia.khepri.core.model.PickedFile
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The files of the photos chosen for a check: made ready to send, and let go once nothing needs them. Letting go
 * outlives the form, which may be closing.
 */
class CheckPhotoFiles
@Inject
constructor(
    @FormPhotos private val files: PickedFiles,
    private val captures: PhotoCaptures,
    @AccountScope private val account: CoroutineScope,
) {
    /** The photo at [uri], from the library or the camera, ready to send; null when it cannot be read. */
    suspend fun prepare(uri: String): PickedFile? = files.read(uri, photo = true)

    /** Where the camera app may write a photo; null when the phone has no room for one. */
    suspend fun startCapture(): String? = captures.create()

    /** What the camera wrote at [uri], or did not, is not needed any more. */
    fun endCapture(uri: String) {
        account.launch { captures.discard(uri) }
    }

    fun letGo(photos: Collection<PickedFile>) {
        account.launch { photos.forEach { files.release(it) } }
    }
}
