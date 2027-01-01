package com.fernandocorreia.khepri.feature.progress.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyScan
import com.fernandocorreia.khepri.feature.progress.domain.model.ScanMethod
import com.fernandocorreia.khepri.feature.progress.domain.repository.BodyScanRepository
import java.time.LocalDate
import javax.inject.Inject

class LoadBodyScans @Inject constructor(private val repository: BodyScanRepository) {
    suspend operator fun invoke(): Outcome<List<BodyScan>> = repository.scans()
}

/** Scans show on the trends alone, which draw the answer, so no other screen is told. */
class AddBodyScan @Inject constructor(private val repository: BodyScanRepository, private val writes: AccountWrites) {
    suspend operator fun invoke(
        scannedOn: LocalDate?,
        method: ScanMethod,
        bodyFatPct: Double,
    ): Outcome<List<BodyScan>> = writes.run { repository.add(scannedOn, method, bodyFatPct) }
}

class DeleteBodyScan
@Inject
constructor(private val repository: BodyScanRepository, private val writes: AccountWrites) {
    suspend operator fun invoke(id: String): Outcome<List<BodyScan>> = writes.run { repository.delete(id) }
}
