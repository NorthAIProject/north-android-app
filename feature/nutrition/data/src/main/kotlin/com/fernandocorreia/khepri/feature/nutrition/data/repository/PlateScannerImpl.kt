package com.fernandocorreia.khepri.feature.nutrition.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.ProgressApi
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.core.network.multipart.PickedFileBodies
import com.fernandocorreia.khepri.core.network.multipart.part
import com.fernandocorreia.khepri.feature.nutrition.data.remote.PlateUploadApi
import com.fernandocorreia.khepri.feature.nutrition.data.remote.toPlateReader
import com.fernandocorreia.khepri.feature.nutrition.data.remote.toScan
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlateReader
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlateScan
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.PlateScanner
import javax.inject.Inject

/** iOS `MealScanService`. */
internal class PlateScannerImpl
@Inject
constructor(
    private val api: ProgressApi,
    private val upload: PlateUploadApi,
    private val bodies: PickedFileBodies,
) : PlateScanner {
    override suspend fun reader(): Outcome<PlateReader?> =
        apiCall(map = { it.toPlateReader() }) { api.getProgressAssist() }

    override suspend fun scan(photo: PickedFile): Outcome<PlateScan> =
        apiCall(map = { it.toScan() }) { upload.scan(bodies.part("photo", photo)) }
}
