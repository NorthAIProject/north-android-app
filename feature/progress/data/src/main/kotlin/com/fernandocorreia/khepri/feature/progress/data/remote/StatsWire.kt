package com.fernandocorreia.khepri.feature.progress.data.remote

import com.fernandocorreia.khepri.core.api.model.HorizonNeedDto
import com.fernandocorreia.khepri.core.api.model.TrainingStatsRevisionDto
import com.fernandocorreia.khepri.feature.progress.domain.model.PlanRevision
import com.fernandocorreia.khepri.feature.progress.domain.model.RevisionKind
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsNeed
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsRange
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsState
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits

/*
 * The open strings every training stats response shares. A value this build does not know maps to the neutral case of
 * its type and never fails the response.
 */

internal fun String.toStatsState(): StatsState =
    when (this) {
        "ready" -> StatsState.Ready
        "needs_data" -> StatsState.NeedsData
        else -> StatsState.Other
    }

internal fun String.toStatsUnits(): StatsUnits = if (this == "imperial") StatsUnits.Imperial else StatsUnits.Metric

/** The window a response says it covers; null for one this build does not know. */
internal fun String.toStatsRange(): StatsRange? = StatsRange.entries.firstOrNull { it.wire == this }

/** The `range` query value. */
internal val StatsRange.wire: String
    get() =
        when (this) {
            StatsRange.Week -> "week"
            StatsRange.Month -> "month"
            StatsRange.Quarter -> "quarter"
            StatsRange.Year -> "year"
        }

internal fun List<HorizonNeedDto>.toNeeds(): List<StatsNeed> = map { StatsNeed(it.code, it.have, it.want, it.text) }

internal fun List<TrainingStatsRevisionDto>.toRevisions(): List<PlanRevision> = map {
    PlanRevision(it.date, it.kind.toRevisionKind(), it.text)
}

private fun String.toRevisionKind(): RevisionKind =
    when (this) {
        "generated" -> RevisionKind.Generated
        "edited" -> RevisionKind.Edited
        "switched" -> RevisionKind.Switched
        else -> RevisionKind.Other
    }
