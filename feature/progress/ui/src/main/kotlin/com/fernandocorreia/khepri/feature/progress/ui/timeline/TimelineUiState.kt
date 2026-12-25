package com.fernandocorreia.khepri.feature.progress.ui.timeline

import androidx.compose.runtime.Immutable
import com.fernandocorreia.khepri.feature.progress.domain.model.Timeline
import com.fernandocorreia.khepri.feature.progress.domain.model.TimelineFilter
import com.fernandocorreia.khepri.feature.progress.ui.block.StatsBlock
import java.time.ZoneId

/**
 * What was logged in a window, all of it or one [kind]. [filters] stay through a kind that failed, so another can be
 * picked; [zone] is what the times are read in.
 */
@Immutable
data class TimelineUiState(
    val timeline: StatsBlock<Timeline> = StatsBlock(),
    val filters: List<TimelineFilter> = emptyList(),
    val kind: String? = null,
    val isChoosing: Boolean = false,
    val zone: ZoneId = ZoneId.of("UTC"),
    val pulling: Boolean = false,
)
