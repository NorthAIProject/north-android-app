package com.fernandocorreia.khepri.feature.reviews.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.reviews.domain.model.Report
import com.fernandocorreia.khepri.feature.reviews.domain.model.ReportSummary

interface ReportRepository {
    /** Newest first; the archived ones among the others, or without them. */
    suspend fun reports(archived: Boolean): Outcome<List<ReportSummary>>

    suspend fun report(id: String): Outcome<Report>

    /** Null takes the rating back. */
    suspend fun rate(id: String, helpful: Boolean?): Outcome<Report>

    suspend fun archive(id: String): Outcome<Unit>
}
