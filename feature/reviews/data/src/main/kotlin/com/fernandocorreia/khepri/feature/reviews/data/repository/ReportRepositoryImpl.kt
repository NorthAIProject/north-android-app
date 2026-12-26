package com.fernandocorreia.khepri.feature.reviews.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.ReportsApi
import com.fernandocorreia.khepri.core.api.model.ReportHelpfulRequestDto
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.core.network.apiCallUnit
import com.fernandocorreia.khepri.feature.reviews.data.remote.toReport
import com.fernandocorreia.khepri.feature.reviews.data.remote.toSummary
import com.fernandocorreia.khepri.feature.reviews.domain.model.Report
import com.fernandocorreia.khepri.feature.reviews.domain.model.ReportSummary
import com.fernandocorreia.khepri.feature.reviews.domain.repository.ReportRepository
import javax.inject.Inject

/** iOS `ReportsService`, live only: a report is about a person's health and is never written to disk. */
internal class ReportRepositoryImpl @Inject constructor(private val api: ReportsApi) : ReportRepository {
    override suspend fun reports(archived: Boolean): Outcome<List<ReportSummary>> =
        apiCall(map = { list -> list.reports.map { it.toSummary() } }) { api.listReports(archived) }

    override suspend fun report(id: String): Outcome<Report> = apiCall(map = { it.toReport() }) { api.getReport(id) }

    override suspend fun rate(id: String, helpful: Boolean?): Outcome<Report> =
        apiCall(map = { it.toReport() }) { api.rateReport(id, ReportHelpfulRequestDto(helpful)) }

    override suspend fun archive(id: String): Outcome<Unit> = apiCallUnit { api.archiveReport(id) }
}
