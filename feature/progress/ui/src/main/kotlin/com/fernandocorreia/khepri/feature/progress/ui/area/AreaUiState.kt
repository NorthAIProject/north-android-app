package com.fernandocorreia.khepri.feature.progress.ui.area

import androidx.compose.runtime.Immutable
import com.fernandocorreia.khepri.core.model.InsightsArea
import com.fernandocorreia.khepri.feature.progress.domain.model.AreaPage
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyStats
import com.fernandocorreia.khepri.feature.progress.domain.model.EatingHabits
import com.fernandocorreia.khepri.feature.progress.domain.model.Lifting
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.ui.block.StatsBlock
import java.time.ZoneId

/**
 * One area over the window Insights shows. [trend] stands on the Body page, [lifting] on Training and [eating] on
 * Nutrition; each is its own request, so the page shows without it. [units] are what lifting is read in, and [zone]
 * what times are.
 */
@Immutable
data class AreaUiState(
    val area: InsightsArea,
    val range: String,
    val page: StatsBlock<AreaPage> = StatsBlock(),
    val trend: StatsBlock<BodyStats> = StatsBlock(),
    val lifting: StatsBlock<Lifting> = StatsBlock(),
    val eating: StatsBlock<EatingHabits> = StatsBlock(),
    val units: StatsUnits = StatsUnits.Metric,
    val zone: ZoneId = ZoneId.of("UTC"),
    val pulling: Boolean = false,
)
