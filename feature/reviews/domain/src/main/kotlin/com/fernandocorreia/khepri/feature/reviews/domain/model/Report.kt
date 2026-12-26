package com.fernandocorreia.khepri.feature.reviews.domain.model

import java.time.Instant
import java.time.LocalDate

/** A report at the end of each week, a briefing each morning. */
enum class ReportKind {
    Weekly,
    Briefing,
}

enum class ReportStatus {
    BeingWritten,
    Ready,
    Failed,
}

/** One of the coach's written reviews, as listed. [writtenAt] is null until it is ready. */
data class ReportSummary(
    val id: String,
    val kind: ReportKind,
    val title: String,
    val from: LocalDate,
    val until: LocalDate,
    val status: ReportStatus,
    val writtenAt: Instant?,
    val archived: Boolean,
)

/** A report with its [body], in Markdown. [helpful] is null until it is rated. */
data class Report(val summary: ReportSummary, val body: String, val helpful: Boolean?)
