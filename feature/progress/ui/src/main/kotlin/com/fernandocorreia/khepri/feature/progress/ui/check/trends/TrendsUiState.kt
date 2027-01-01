package com.fernandocorreia.khepri.feature.progress.ui.check.trends

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyScan
import com.fernandocorreia.khepri.feature.progress.domain.model.NumberProblem
import com.fernandocorreia.khepri.feature.progress.domain.model.PoseState
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressCheck
import com.fernandocorreia.khepri.feature.progress.domain.model.ScanMethod
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.domain.model.TrendMetric
import com.fernandocorreia.khepri.feature.progress.domain.model.TrendPoint
import com.fernandocorreia.khepri.feature.progress.domain.model.posed
import com.fernandocorreia.khepri.feature.progress.domain.model.stretches
import com.fernandocorreia.khepri.feature.progress.domain.model.trend
import java.time.LocalDate

/** The checks, newest first, and the scans, null when those could not be read. */
data class TrendsPage(val checks: List<ProgressCheck>, val scans: List<BodyScan>?)

sealed interface TrendsOverlay {
    data object Metric : TrendsOverlay

    data object Calendar : TrendsOverlay

    data object Method : TrendsOverlay

    data class Delete(val scan: BodyScan) : TrendsOverlay
}

/** A scan as it is typed in. Without a date it is today's. */
data class ScanDraft(
    val scannedOn: LocalDate? = null,
    val method: ScanMethod = ScanMethod.Dexa,
    val text: String = "",
    val problem: NumberProblem? = null,
) {
    val percent: Double?
        get() = text.trim().replace(',', '.').takeIf(NUMBER::matches)?.toDouble()

    companion object {
        /** What the server takes for a scan. */
        const val LEAST = 1.0
        const val MOST = 75.0
        private val NUMBER = Regex("""\d+\.?\d*|\.\d+""")
    }
}

data class TrendsUiState(
    val today: LocalDate,
    val page: PageState<TrendsPage> = PageState(),
    val units: StatsUnits = StatsUnits.Metric,
    val metric: TrendMetric = TrendMetric.BodyFat,
    val pose: PoseState = PoseState.Relaxed,
    val draft: ScanDraft = ScanDraft(),
    val isPending: Boolean = false,
    val error: AppError? = null,
    val overlay: TrendsOverlay? = null,
) {
    /** Flexed photos read leaner, so they have a trend of their own; asked about only once there is such a check. */
    fun hasPoses(page: TrendsPage): Boolean = metric.dependsOnPose && page.checks.any { it.pose == PoseState.Flexed }

    fun stretches(page: TrendsPage): List<List<TrendPoint>> {
        val checks = if (hasPoses(page)) page.checks.posed(pose) else page.checks
        return checks.trend(metric).stretches()
    }

    /** A scan measures body fat, and is a point of its own there. */
    fun marks(page: TrendsPage): List<BodyScan> =
        if (metric == TrendMetric.BodyFat) page.scans.orEmpty().sortedBy { it.scannedOn } else emptyList()
}

sealed interface TrendsEvent {
    data class Show(val overlay: TrendsOverlay?) : TrendsEvent

    data class Metric(val metric: TrendMetric) : TrendsEvent

    data class Standing(val pose: PoseState) : TrendsEvent

    /** What is typed of a scan. */
    data class Draft(val draft: ScanDraft) : TrendsEvent

    data object AddScan : TrendsEvent

    data class DeleteScan(val id: String) : TrendsEvent

    data object Refresh : TrendsEvent

    data object Back : TrendsEvent
}
