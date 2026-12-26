package com.fernandocorreia.khepri.feature.progress.ui.insights

import androidx.compose.runtime.Immutable
import com.fernandocorreia.khepri.feature.progress.domain.model.HealthMetric
import com.fernandocorreia.khepri.feature.progress.domain.model.InsightsSummary
import com.fernandocorreia.khepri.feature.progress.domain.model.InsightsWindow
import com.fernandocorreia.khepri.feature.progress.domain.model.Recovery
import com.fernandocorreia.khepri.feature.progress.ui.block.StatsBlock

/**
 * The Progress tab. [range] is the window picked; until its answer comes the summary shown is still the last one's.
 * Health and recovery are over their own windows and fail on their own.
 */
@Immutable
data class InsightsUiState(
    val range: String = DEFAULT_RANGE,
    val summary: StatsBlock<InsightsSummary> = StatsBlock(),
    val health: StatsBlock<List<HealthMetric>> = StatsBlock(),
    val recovery: Recovery? = null,
    /** The windows the server offers, none before the first answer. They outlive a window that failed. */
    val windows: List<InsightsWindow> = emptyList(),
    val isChoosing: Boolean = false,
    val pulling: Boolean = false,
) {
    /** Another window was picked and its answer is on the way. */
    val isSwitching: Boolean
        get() = summary.value?.let { it.range.key != range } == true

    internal companion object {
        /** The most somebody can take in at a glance; the server's own default is today. */
        const val DEFAULT_RANGE = "week"
    }
}
