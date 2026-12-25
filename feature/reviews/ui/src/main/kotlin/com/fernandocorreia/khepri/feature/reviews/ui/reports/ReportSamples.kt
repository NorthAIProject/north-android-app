package com.fernandocorreia.khepri.feature.reviews.ui.reports

import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.core.ui.markdown.markdownDocument
import com.fernandocorreia.khepri.feature.reviews.domain.model.Report
import com.fernandocorreia.khepri.feature.reviews.domain.model.ReportKind
import com.fernandocorreia.khepri.feature.reviews.domain.model.ReportStatus
import com.fernandocorreia.khepri.feature.reviews.domain.model.ReportSummary
import com.fernandocorreia.khepri.feature.reviews.ui.reports.detail.ReadableReport
import com.fernandocorreia.khepri.feature.reviews.ui.reports.detail.ReportUiState
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/** iOS `PreviewReports`. */
internal val previewReportsNow: Instant = Instant.parse("2026-10-14T09:00:00Z")

private val weekly =
    ReportSummary(
        id = "w",
        kind = ReportKind.Weekly,
        title = "A steady week, short on sleep",
        from = LocalDate.of(2026, 10, 5),
        until = LocalDate.of(2026, 10, 11),
        status = ReportStatus.Ready,
        writtenAt = previewReportsNow - Duration.ofDays(2),
        archived = false,
    )
private val briefing =
    ReportSummary(
        id = "b",
        kind = ReportKind.Briefing,
        title = "Bom dia, Ana",
        from = LocalDate.of(2026, 10, 14),
        until = LocalDate.of(2026, 10, 14),
        status = ReportStatus.Ready,
        writtenAt = previewReportsNow - Duration.ofHours(2),
        archived = false,
    )
internal val previewReportList: List<ReportSummary> =
    listOf(
        weekly.copy(id = "p", title = "This week", status = ReportStatus.BeingWritten, writtenAt = null),
        briefing,
        weekly,
        weekly.copy(id = "f", title = "Week of 28 September", status = ReportStatus.Failed, writtenAt = null),
        weekly.copy(id = "a", title = "Back to four sessions", archived = true),
    )
internal val previewReports = ReportsUiState(PageState(Loadable.Content(previewReportList)), now = previewReportsNow)

internal val previewWeeklyReport =
    Report(
        weekly,
        """
        # A steady week, short on sleep

        Ana, you trained four times and checked in five days out of seven.
        Sleep averaged **6.4 h**, the lowest in a month.

        ## What moved

        - Squat top set went from 80 to **85 kg**.
        - You wrote "finally felt strong on the Thursday run".

        ## What stalled

        Wednesday and Friday check-ins both said energy 2/5, each after a night under six hours.

        ## Next week

        1. Keep Monday's lower-body session as planned.
        2. Lights out by 23:00 on the three nights before training.
        """
            .trimIndent(),
        helpful = true,
    )
internal val previewBriefing =
    Report(
        briefing,
        """
        Hoje a recuperação está **baixa** e tens treino de pernas marcado.
        Se quiseres, usa "Take it lighter" no cartão de treino.

        O último check-in foi ontem à noite: energia 3/5.
        """
            .trimIndent(),
        helpful = null,
    )

internal fun Report.shown(): ReportUiState =
    ReportUiState(
        PageState(Loadable.Content(ReadableReport(this, markdownDocument(body)))),
        now = previewReportsNow,
    )

internal val previewReport = previewWeeklyReport.shown()
