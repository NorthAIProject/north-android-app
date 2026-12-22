package com.fernandocorreia.khepri.feature.progress.ui.stats

import androidx.compose.runtime.Immutable
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyStats
import com.fernandocorreia.khepri.feature.progress.domain.model.MonthSteps
import com.fernandocorreia.khepri.feature.progress.domain.model.MonthlyChanges
import com.fernandocorreia.khepri.feature.progress.domain.model.PlanAdherence
import com.fernandocorreia.khepri.feature.progress.domain.model.StrengthStats
import com.fernandocorreia.khepri.feature.progress.domain.model.TrainingBalance
import com.fernandocorreia.khepri.feature.progress.ui.block.StatsBlock
import java.time.LocalDate
import java.time.YearMonth

/**
 * Training Stats, a block per request. [month] is the month asked for, or the one the server picked; null until either
 * is known. [pickedWeek] is the Monday stepped to, or null for the week [TrainingBalance.defaultWeek] names.
 */
@Immutable
data class TrainingStatsUiState(
    val changes: StatsBlock<MonthlyChanges> = StatsBlock(),
    val month: YearMonth? = null,
    val steps: MonthSteps? = null,
    val plan: StatsBlock<PlanAdherence> = StatsBlock(),
    val strength: StatsBlock<StrengthStats> = StatsBlock(),
    val balance: StatsBlock<TrainingBalance> = StatsBlock(),
    val pickedWeek: LocalDate? = null,
    val body: StatsBlock<BodyStats> = StatsBlock(),
    val pulling: Boolean = false,
) {
    private val blocks: List<StatsBlock<*>>
        get() = listOf(changes, plan, strength, balance, body)

    /** No part exists on this server yet: one calm line for the whole screen instead of five. */
    val isUnavailable: Boolean
        get() = blocks.all { it.isMissing }

    /** One line for the screen, however many parts kept older content. */
    val refreshError: AppError?
        get() = blocks.firstNotNullOfOrNull { it.refreshError }
}
