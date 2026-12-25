package com.fernandocorreia.khepri.feature.reviews.data.remote

import com.fernandocorreia.khepri.core.api.model.ReportDetailDto
import com.fernandocorreia.khepri.core.api.model.ReportSummaryDto
import com.fernandocorreia.khepri.feature.reviews.domain.model.Report
import com.fernandocorreia.khepri.feature.reviews.domain.model.ReportKind
import com.fernandocorreia.khepri.feature.reviews.domain.model.ReportStatus
import com.fernandocorreia.khepri.feature.reviews.domain.model.ReportSummary
import java.time.LocalDate

internal fun ReportSummaryDto.toSummary() =
    ReportSummary(
        id = id,
        kind = if (kind == ReportSummaryDto.Kind.WEEKLY) ReportKind.Weekly else ReportKind.Briefing,
        title = title,
        from = LocalDate.parse(periodStart),
        until = LocalDate.parse(periodEnd),
        status =
            when (status) {
                ReportSummaryDto.Status.PENDING -> ReportStatus.BeingWritten
                ReportSummaryDto.Status.FAILED -> ReportStatus.Failed
                // A state added later opens the page, which says what is wrong if there is nothing to read.
                ReportSummaryDto.Status.READY,
                ReportSummaryDto.Status.UNKNOWN -> ReportStatus.Ready
            },
        writtenAt = generatedAt,
        archived = archived,
    )

internal fun ReportDetailDto.toReport() =
    Report(
        ReportSummaryDto(
                id = id,
                kind = ReportSummaryDto.Kind.entries.first { it.value == kind.value },
                title = title,
                periodStart = periodStart,
                periodEnd = periodEnd,
                status = ReportSummaryDto.Status.entries.first { it.value == status.value },
                archived = archived,
                generatedAt = generatedAt,
            )
            .toSummary(),
        body = body,
        helpful = helpful,
    )
