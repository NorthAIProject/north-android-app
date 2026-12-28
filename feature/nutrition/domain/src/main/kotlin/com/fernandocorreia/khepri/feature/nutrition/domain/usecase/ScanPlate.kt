package com.fernandocorreia.khepri.feature.nutrition.domain.usecase

import com.fernandocorreia.khepri.core.common.FormPhotos
import com.fernandocorreia.khepri.core.common.PhotoCaptures
import com.fernandocorreia.khepri.core.common.PickedFiles
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.nutrition.domain.model.LoggedPlate
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlateReader
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlateScan
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.FoodLogRepository
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.PlateScanner
import javax.inject.Inject
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** Null when nobody may read photos. */
class LoadPlateReader @Inject constructor(private val scanner: PlateScanner) {
    suspend operator fun invoke(): Outcome<PlateReader?> = scanner.reader()
}

/** Gives the camera app somewhere to write a photo of a plate, which [ScanPlate] deletes once read. */
class TakePlatePhoto @Inject constructor(private val captures: PhotoCaptures) {
    /** Null when the phone has no room for one. */
    suspend fun start(): String? = captures.create()

    /** No photo was taken after all. */
    suspend fun giveUp(uri: String) = captures.discard(uri)
}

/**
 * Reads the plate in a photo, picked or taken. Nothing is stored, here or on the server; what the phone prepared for
 * the upload is deleted however it ends.
 */
class ScanPlate
@Inject
constructor(
    @FormPhotos private val files: PickedFiles,
    private val captures: PhotoCaptures,
    private val scanner: PlateScanner,
) {
    /** Null when the photo cannot be read on the phone. */
    suspend operator fun invoke(uri: String): Outcome<PlateScan>? {
        val photo =
            try {
                files.read(uri, photo = true)
            } finally {
                // Only a capture is deleted; a photo of the library is not one.
                withContext(NonCancellable) { captures.discard(uri) }
            } ?: return null
        return try {
            scanner.scan(photo)
        } finally {
            withContext(NonCancellable) { files.release(photo) }
        }
    }
}

class LogPlate @Inject constructor(private val repository: FoodLogRepository, private val writes: NutritionWrites) {
    suspend operator fun invoke(plate: LoggedPlate): Outcome<Unit> =
        writes.run(DataScope.Nutrition, DataScope.Day) { repository.logPlate(plate) }
}
