package com.fernandocorreia.khepri.feature.progress.data.photo

import android.graphics.Bitmap
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.feature.progress.domain.model.FaceBounds
import com.fernandocorreia.khepri.feature.progress.domain.model.FaceBox
import com.fernandocorreia.khepri.feature.progress.domain.photo.FaceFinder
import com.fernandocorreia.khepri.feature.progress.domain.photo.FacePlace
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** The faces in a picture, in its pixels. Empty when there are none, and when nothing could look. */
internal fun interface FaceDetection {
    suspend fun faces(picture: Bitmap): List<FaceBounds>
}

internal class PhoneFaceFinder
@Inject
constructor(
    private val decoder: PhotoDecoder,
    private val detection: FaceDetection,
    private val dispatchers: DispatcherProvider,
) : FaceFinder {
    override suspend fun find(photo: PickedFile): FacePlace =
        withContext(dispatchers.io) {
            val picture = decoder.decode(photo, LOOKED_AT_PX)
            // A photo that cannot be opened has no shape either; it is not sent, so any box will do.
            val width = picture?.width ?: 1
            val height = picture?.height ?: 1
            val faces = picture?.let { withTimeoutOrNull(PATIENCE) { detection.faces(it) } }.orEmpty()
            val found = FaceBox.around(faces, width, height)
            FacePlace(found ?: FaceBox.guess(width, height), isFound = found != null)
        }

    private companion object {
        /** Someone standing fills the photo, so a face is small in it. */
        const val LOOKED_AT_PX = 1600
        val PATIENCE = 5.seconds
    }
}
