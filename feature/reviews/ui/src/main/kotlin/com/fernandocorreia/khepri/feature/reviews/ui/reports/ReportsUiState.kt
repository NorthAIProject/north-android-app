package com.fernandocorreia.khepri.feature.reviews.ui.reports

import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.reviews.domain.model.ReportSummary
import java.time.Instant

data class ReportsUiState(
    val page: PageState<List<ReportSummary>> = PageState(),
    val archived: Boolean = false,
    val now: Instant = Instant.EPOCH,
)

sealed interface ReportsEvent {
    data class ShowArchived(val archived: Boolean) : ReportsEvent

    data class Open(val id: String) : ReportsEvent

    data object Refresh : ReportsEvent

    data object Back : ReportsEvent
}
