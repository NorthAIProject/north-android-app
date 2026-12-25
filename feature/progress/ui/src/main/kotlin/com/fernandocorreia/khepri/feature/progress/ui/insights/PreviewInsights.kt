package com.fernandocorreia.khepri.feature.progress.ui.insights

import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.progress.domain.model.AreaScore
import com.fernandocorreia.khepri.feature.progress.domain.model.Change
import com.fernandocorreia.khepri.feature.progress.domain.model.HealthMetric
import com.fernandocorreia.khepri.feature.progress.domain.model.InsightsRange
import com.fernandocorreia.khepri.feature.progress.domain.model.InsightsSummary
import com.fernandocorreia.khepri.feature.progress.domain.model.InsightsWindow
import com.fernandocorreia.khepri.feature.progress.domain.model.PinnedNumber
import com.fernandocorreia.khepri.feature.progress.domain.model.Recovery
import com.fernandocorreia.khepri.feature.progress.domain.model.RecoverySignal
import com.fernandocorreia.khepri.feature.progress.domain.model.UsualState
import com.fernandocorreia.khepri.feature.progress.ui.block.StatsBlock

/** A window with something in every section, for `@Preview`s only. */
@Suppress("MagicNumber")
internal fun previewInsights(): InsightsUiState {
    val windows = listOf(InsightsWindow("week", "Last 7 days"), InsightsWindow("month", "Last 30 days"))
    val recent = listOf(7.2, 6.8, 7.9, 7.4, 6.9)
    return InsightsUiState(
        summary =
            StatsBlock(
                Loadable.Content(
                    InsightsSummary(
                        range = InsightsRange("week", "Last 7 days", windows),
                        scores =
                            listOf(
                                AreaScore("body", "Body", 72, "OK", "Water carried this.", true),
                                AreaScore("nutrition", "Nutrition", 0, "", "", false),
                            ),
                        pinned = listOf(PinnedNumber("Sleep", "7.3 h", "a night", Change(1, 4.5), "sleep", recent)),
                        highlights = listOf("Best night: Wednesday, 7.9 h."),
                        onTrack = 1,
                        judged = 1,
                        isEmpty = false,
                    )
                )
            ),
        health =
            StatsBlock(Loadable.Content(listOf(HealthMetric("steps", "Steps", "11200", recent, UsualState.Above)))),
        recovery =
            Recovery(72, "Near your usual", false, listOf(RecoverySignal("hrv", "HRV", "56ms", UsualState.Usual))),
        windows = windows,
    )
}
