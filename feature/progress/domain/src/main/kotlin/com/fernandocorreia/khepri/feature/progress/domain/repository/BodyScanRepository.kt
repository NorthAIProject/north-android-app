package com.fernandocorreia.khepri.feature.progress.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyScan
import com.fernandocorreia.khepri.feature.progress.domain.model.ScanMethod
import java.time.LocalDate

/** Results of real scans. Each change answers with all of them, newest first. */
interface BodyScanRepository {
    suspend fun scans(): Outcome<List<BodyScan>>

    /** Without a date it is the server's today. */
    suspend fun add(scannedOn: LocalDate?, method: ScanMethod, bodyFatPct: Double): Outcome<List<BodyScan>>

    suspend fun delete(id: String): Outcome<List<BodyScan>>
}
