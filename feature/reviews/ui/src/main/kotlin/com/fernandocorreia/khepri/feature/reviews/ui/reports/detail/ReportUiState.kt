package com.fernandocorreia.khepri.feature.reviews.ui.reports.detail

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.core.ui.markdown.MarkdownDocument
import com.fernandocorreia.khepri.feature.reviews.domain.model.Report
import com.fernandocorreia.khepri.feature.reviews.domain.model.ReportStatus
import java.time.Instant

/** A report and its text, ready to draw. */
data class ReadableReport(val report: Report, val text: MarkdownDocument)

/** [rating] is one on its way to the server, shown as if it were there. */
data class ReportUiState(
    val page: PageState<ReadableReport> = PageState(),
    val rating: Rating? = null,
    val archiving: Boolean = false,
    val error: AppError? = null,
    val now: Instant = Instant.EPOCH,
) {
    /** A null [helpful] takes the rating back. */
    data class Rating(val helpful: Boolean?)

    private val report: Report?
        get() = (page.content as? Loadable.Content)?.value?.report

    val helpful: Boolean?
        get() = if (rating != null) rating.helpful else report?.helpful

    val canRate: Boolean
        get() = report?.summary?.status == ReportStatus.Ready

    val canArchive: Boolean
        get() = report?.summary?.archived == false
}

sealed interface ReportEvent {
    /** The answer tapped; the one already given is taken back. */
    data class Rate(val helpful: Boolean) : ReportEvent

    data object Archive : ReportEvent

    data object Refresh : ReportEvent

    data object Back : ReportEvent
}
