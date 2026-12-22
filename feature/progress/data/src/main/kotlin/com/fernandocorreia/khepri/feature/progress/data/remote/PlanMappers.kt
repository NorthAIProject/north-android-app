package com.fernandocorreia.khepri.feature.progress.data.remote

import com.fernandocorreia.khepri.core.api.model.TrainingStatsChangeDto
import com.fernandocorreia.khepri.core.api.model.TrainingStatsChangesDto
import com.fernandocorreia.khepri.core.api.model.TrainingStatsPlanDto
import com.fernandocorreia.khepri.feature.progress.domain.model.ChangeDirection
import com.fernandocorreia.khepri.feature.progress.domain.model.ChangeFamily
import com.fernandocorreia.khepri.feature.progress.domain.model.MonthlyChanges
import com.fernandocorreia.khepri.feature.progress.domain.model.PlanAdherence
import com.fernandocorreia.khepri.feature.progress.domain.model.PlanWeek
import com.fernandocorreia.khepri.feature.progress.domain.model.StatChange
import java.time.YearMonth

internal fun TrainingStatsPlanDto.toPlanAdherence(): PlanAdherence =
    PlanAdherence(
        hasPlan = hasPlan,
        state = state.toStatsState(),
        needs = needs.toNeeds(),
        weeks = weeks.map { PlanWeek(it.weekStart, it.planned, it.done, it.setsPrescribed, it.setsDone, it.onTarget) },
        sessionsPct = sessionsPct,
        setsPct = setsPct,
        weeksOnTarget = weeksOnTarget,
        weeksCounted = weeksCounted,
        revisions = revisions.toRevisions(),
        read = read,
    )

/** A `month` that is not YYYY-MM throws, which `apiCall` answers as an invalid response: stepping needs the month. */
internal fun TrainingStatsChangesDto.toMonthlyChanges(): MonthlyChanges =
    MonthlyChanges(
        month = YearMonth.parse(month),
        units = units.toStatsUnits(),
        state = state.toStatsState(),
        needs = needs.toNeeds(),
        items = items.map { it.toStatChange() },
        read = read,
    )

private fun TrainingStatsChangeDto.toStatChange(): StatChange =
    StatChange(key = key, family = family.toChangeFamily(), direction = direction.toChangeDirection(), text = text)

private fun String.toChangeFamily(): ChangeFamily =
    when (this) {
        "strength" -> ChangeFamily.Strength
        "dose" -> ChangeFamily.Dose
        "adherence" -> ChangeFamily.Adherence
        "body" -> ChangeFamily.Body
        else -> ChangeFamily.Other
    }

private fun String.toChangeDirection(): ChangeDirection =
    when (this) {
        "up" -> ChangeDirection.Up
        "down" -> ChangeDirection.Down
        else -> ChangeDirection.Other
    }
