package com.fernandocorreia.khepri.feature.progress.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.ProgressApi
import com.fernandocorreia.khepri.core.api.model.BodyScanInputDto
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.progress.data.remote.toScans
import com.fernandocorreia.khepri.feature.progress.data.remote.wire
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyScan
import com.fernandocorreia.khepri.feature.progress.domain.model.ScanMethod
import com.fernandocorreia.khepri.feature.progress.domain.repository.BodyScanRepository
import java.time.LocalDate
import javax.inject.Inject

internal class BodyScanRepositoryImpl @Inject constructor(private val api: ProgressApi) : BodyScanRepository {
    override suspend fun scans(): Outcome<List<BodyScan>> = apiCall(map = { it.toScans() }) { api.listBodyScans() }

    override suspend fun add(scannedOn: LocalDate?, method: ScanMethod, bodyFatPct: Double): Outcome<List<BodyScan>> =
        apiCall(map = { it.toScans() }) { api.addBodyScan(BodyScanInputDto(method.wire, bodyFatPct, scannedOn)) }

    override suspend fun delete(id: String): Outcome<List<BodyScan>> =
        apiCall(map = { it.toScans() }) { api.deleteBodyScan(id) }
}
