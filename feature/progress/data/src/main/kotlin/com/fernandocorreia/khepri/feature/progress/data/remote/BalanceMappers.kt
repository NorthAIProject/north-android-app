package com.fernandocorreia.khepri.feature.progress.data.remote

import com.fernandocorreia.khepri.core.api.model.TrainingStatsBalanceDto
import com.fernandocorreia.khepri.core.api.model.TrainingStatsLoadDto
import com.fernandocorreia.khepri.core.api.model.TrainingStatsMuscleDoseDto
import com.fernandocorreia.khepri.core.api.model.TrainingStatsPairDto
import com.fernandocorreia.khepri.core.api.model.TrainingStatsPairSideDto
import com.fernandocorreia.khepri.feature.progress.domain.model.BalancePair
import com.fernandocorreia.khepri.feature.progress.domain.model.BalanceWeek
import com.fernandocorreia.khepri.feature.progress.domain.model.LoadPosition
import com.fernandocorreia.khepri.feature.progress.domain.model.LoadWeek
import com.fernandocorreia.khepri.feature.progress.domain.model.MuscleDose
import com.fernandocorreia.khepri.feature.progress.domain.model.PairSide
import com.fernandocorreia.khepri.feature.progress.domain.model.TrainingBalance
import com.fernandocorreia.khepri.feature.progress.domain.model.WeeklyLoad

internal fun TrainingStatsBalanceDto.toTrainingBalance(): TrainingBalance =
    TrainingBalance(
        units = units.toStatsUnits(),
        weeks = weeks.map { week -> BalanceWeek(week.weekStart, week.muscles.map { it.toMuscleDose() }) },
        pairs = pairs.map { it.toBalancePair() },
        load = load.toWeeklyLoad(),
        unmappedSets = unmappedSets,
        state = state.toStatsState(),
        needs = needs.toNeeds(),
        read = read,
    )

private fun TrainingStatsMuscleDoseDto.toMuscleDose(): MuscleDose =
    MuscleDose(
        muscle = muscle,
        label = label,
        sets = sets,
        planned = planned,
        plannedLow = plannedLow,
        plannedHigh = plannedHigh,
        previousSets = previousSets,
    )

private fun TrainingStatsPairDto.toBalancePair(): BalancePair = BalancePair(key, a.toPairSide(), b.toPairSide(), read)

private fun TrainingStatsPairSideDto.toPairSide(): PairSide = PairSide(key, label, sets)

private fun TrainingStatsLoadDto.toWeeklyLoad(): WeeklyLoad =
    WeeklyLoad(
        state = state.toStatsState(),
        needs = needs.toNeeds(),
        weekly = weekly.map { LoadWeek(it.weekStart, it.sets, it.baseline) },
        position = position.toLoadPosition(),
        read = read,
    )

private fun String.toLoadPosition(): LoadPosition =
    when (this) {
        "below" -> LoadPosition.Below
        "steady" -> LoadPosition.Steady
        "above" -> LoadPosition.Above
        else -> LoadPosition.None
    }
