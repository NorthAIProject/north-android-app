package com.fernandocorreia.khepri.feature.progress.ui.lift

import androidx.compose.runtime.Immutable
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftHistory
import com.fernandocorreia.khepri.feature.progress.domain.model.RepRecords
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsRange
import com.fernandocorreia.khepri.feature.progress.domain.model.StrengthStats
import com.fernandocorreia.khepri.feature.progress.ui.block.StatsBlock

/** One lift's page. [records] stay unasked for until [recordsOpen]. */
@Immutable
data class LiftStatsUiState(
    val key: String,
    val name: String,
    val range: StatsRange = StatsRange.Quarter,
    val strength: StatsBlock<StrengthStats> = StatsBlock(),
    val recordsOpen: Boolean = false,
    val records: StatsBlock<RepRecords> = StatsBlock(),
    val pulling: Boolean = false,
    /** False when the lift's forecast opened this page, so the two do not stack up on each other. */
    val linksToHorizon: Boolean = true,
) {
    /** Null when the lift is not among the ones the server follows. */
    val lift: LiftHistory?
        get() = strength.value?.lifts?.firstOrNull { it.key == key }

    val isUnavailable: Boolean
        get() = strength.isMissing && (!recordsOpen || records.isMissing)

    val refreshError: AppError?
        get() = strength.refreshError ?: records.refreshError
}

sealed interface LiftStatsEvent {
    /** The page appeared. A load already running is joined. */
    data object Reload : LiftStatsEvent

    /** Pulled to refresh. */
    data object Refresh : LiftStatsEvent

    data object RetryStrength : LiftStatsEvent

    data object RetryRecords : LiftStatsEvent

    data class PickRange(val range: StatsRange) : LiftStatsEvent

    /** Rep Records opened or closed; the first opening asks for them. */
    data object ToggleRecords : LiftStatsEvent

    /** The same lift looking ahead. */
    data object OpenHorizon : LiftStatsEvent

    data object Back : LiftStatsEvent
}
