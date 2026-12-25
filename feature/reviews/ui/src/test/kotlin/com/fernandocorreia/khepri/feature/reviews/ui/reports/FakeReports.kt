package com.fernandocorreia.khepri.feature.reviews.ui.reports

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.reviews.domain.model.Report
import com.fernandocorreia.khepri.feature.reviews.domain.model.ReportSummary
import com.fernandocorreia.khepri.feature.reviews.domain.repository.ReportRepository
import kotlinx.coroutines.CompletableDeferred

/** Reports as on the server; what was asked for is in [asked]. */
class FakeReports : ReportRepository {
    var listed: List<ReportSummary> = previewReportList
    var report: Report = previewWeeklyReport
    /** Why a read fails, and why a write is refused. */
    var unread: AppError? = null
    var refusal: AppError? = null
    /** Holds each write before it is made, and a read once the server has answered it. */
    var gate: CompletableDeferred<Unit>? = null
    var readGate: CompletableDeferred<Unit>? = null
    val asked = mutableListOf<String>()

    override suspend fun reports(archived: Boolean): Outcome<List<ReportSummary>> {
        asked += if (archived) "archived" else "current"
        return read { listed.filter { archived || !it.archived } }
    }

    override suspend fun report(id: String): Outcome<Report> {
        asked += id
        return read { report }
    }

    private suspend fun <T> read(what: () -> T): Outcome<T> {
        val answer = unread?.let { Outcome.Err(it) } ?: Outcome.Ok(what())
        readGate?.await()
        return answer
    }

    override suspend fun rate(id: String, helpful: Boolean?): Outcome<Report> {
        asked += "rate $helpful"
        gate?.await()
        refusal?.let {
            return Outcome.Err(it)
        }
        report = report.copy(helpful = helpful)
        return Outcome.Ok(report)
    }

    override suspend fun archive(id: String): Outcome<Unit> {
        gate?.await()
        refusal?.let {
            return Outcome.Err(it)
        }
        listed = listed.map { if (it.id == id) it.copy(archived = true) else it }
        return Outcome.Ok(Unit)
    }
}
