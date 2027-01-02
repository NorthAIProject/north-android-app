package com.fernandocorreia.khepri.feature.progress.data.photo

import android.graphics.Bitmap
import com.fernandocorreia.khepri.feature.progress.domain.model.FaceBounds
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection as MlKit
import com.google.mlkit.vision.face.FaceDetectorOptions
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * ML Kit with its model inside the app: the photo stays on the phone. It looks for where faces are and nothing else, so
 * no landmarks, no smiles and no tracking are asked for.
 */
internal class MlKitFaceDetection @Inject constructor() : FaceDetection {
    override suspend fun faces(picture: Bitmap): List<FaceBounds> {
        val detector =
            try {
                MlKit.getClient(OPTIONS)
            } catch (expected: IllegalStateException) {
                // It did not start with the app, so there is nothing to look with and the person places the box.
                return emptyList()
            }
        return suspendCancellableCoroutine { answer ->
            detector.process(InputImage.fromBitmap(picture, 0)).addOnCompleteListener { task ->
                detector.close()
                val faces = if (task.isSuccessful) task.result.orEmpty() else emptyList()
                if (answer.isActive) answer.resume(faces.map { it.bounds() })
            }
        }
    }

    private fun Face.bounds() =
        with(boundingBox) { FaceBounds(left.toDouble(), top.toDouble(), right.toDouble(), bottom.toDouble()) }

    private companion object {
        /** The narrowest face looked for, in parts of the photo's width. */
        const val NARROWEST = 0.05f
        val OPTIONS: FaceDetectorOptions =
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                .setMinFaceSize(NARROWEST)
                .build()
    }
}
