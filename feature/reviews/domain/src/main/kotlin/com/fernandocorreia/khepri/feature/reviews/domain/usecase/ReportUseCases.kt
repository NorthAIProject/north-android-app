package com.fernandocorreia.khepri.feature.reviews.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.reviews.domain.model.Report
import com.fernandocorreia.khepri.feature.reviews.domain.model.ReportSummary
import com.fernandocorreia.khepri.feature.reviews.domain.repository.ReportRepository
import javax.inject.Inject

class LoadReports @Inject constructor(private val repository: ReportRepository) {
    suspend operator fun invoke(archived: Boolean): Outcome<List<ReportSummary>> = repository.reports(archived)
}

class LoadReport @Inject constructor(private val repository: ReportRepository) {
    suspend operator fun invoke(id: String): Outcome<Report> = repository.report(id)
}

/** Only the report's own page shows a rating, so nothing else is told to reload. */
class RateReport @Inject constructor(private val repository: ReportRepository, private val writes: AccountWrites) {
    suspend operator fun invoke(id: String, helpful: Boolean?): Outcome<Report> = writes.run {
        repository.rate(id, helpful)
    }
}

class ArchiveReport
@Inject
constructor(
    private val repository: ReportRepository,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(id: String): Outcome<Unit> = writes.run {
        repository.archive(id).also { if (it is Outcome.Ok) bus.changed(DataScope.Reports) }
    }
}
