package com.fernandocorreia.khepri.feature.progress.data.remote

import com.fernandocorreia.khepri.core.api.model.StatsDayValueDto
import com.fernandocorreia.khepri.core.api.model.StatsEatingDto
import com.fernandocorreia.khepri.core.api.model.StatsGroupDto
import com.fernandocorreia.khepri.core.api.model.StatsPatternsDto
import com.fernandocorreia.khepri.core.api.model.StatsSleepDto
import com.fernandocorreia.khepri.feature.progress.domain.model.DatedAmount
import com.fernandocorreia.khepri.feature.progress.domain.model.DayGroup
import com.fernandocorreia.khepri.feature.progress.domain.model.EatingHabits
import com.fernandocorreia.khepri.feature.progress.domain.model.EatingSlot
import com.fernandocorreia.khepri.feature.progress.domain.model.LoggedFood
import com.fernandocorreia.khepri.feature.progress.domain.model.Night
import com.fernandocorreia.khepri.feature.progress.domain.model.PatternFinding
import com.fernandocorreia.khepri.feature.progress.domain.model.PatternsPage
import com.fernandocorreia.khepri.feature.progress.domain.model.SleepPage
import com.fernandocorreia.khepri.feature.progress.domain.model.SleepSchedule
import com.fernandocorreia.khepri.feature.progress.domain.model.SleepStage
import com.fernandocorreia.khepri.feature.progress.domain.model.StageShare

/** The server sends 0 for a figure no log gives, which would read as a measurement: it is null here. */
internal fun Double?.known(): Double? = this?.takeIf { it > 0 }

private fun Int.known(): Int? = takeIf { it > 0 }

internal fun List<StatsDayValueDto>.toAmounts(): List<DatedAmount> = map { DatedAmount(it.date, it.value) }

internal fun StatsSleepDto.toSleepPage(): SleepPage =
    SleepPage(
        nights = nights.map { Night(it.date, it.minutes) },
        targetMinutes = targetMinutes,
        avgMinutes = avgMinutes,
        debtMinutes = debtMinutes,
        nightsOnTarget = nightsOnTarget,
        schedule = if (hasTimes) SleepSchedule(avgBedtime, avgWake, bedtimeSpreadMinutes, wakeSpreadMinutes) else null,
        weekdayAvgMinutes = weekdayAvgMinutes.known(),
        weekendAvgMinutes = weekendAvgMinutes.known(),
        stages = SleepStage.entries.mapNotNull { stage -> stageShare[stage.wire]?.let { StageShare(stage, it) } },
    )

private val SleepStage.wire: String
    get() =
        when (this) {
            SleepStage.Deep -> "deep"
            SleepStage.Rem -> "rem"
            SleepStage.Core -> "core"
        }

internal fun StatsPatternsDto.toPatternsPage(): PatternsPage =
    PatternsPage(
        days = days,
        findings =
            findings.map {
                PatternFinding(it.key, it.title, it.detail, it.unit, it.a.toDayGroup(), it.b.toDayGroup())
            },
    )

private fun StatsGroupDto.toDayGroup(): DayGroup = DayGroup(label, mean, days)

internal fun StatsEatingDto.toEatingHabits(): EatingHabits =
    EatingHabits(
        daysLogged = daysLogged,
        goalKcal = goalKcal.known(),
        onTargetDays = onTargetDays,
        goalProteinG = goalProteinG.known(),
        proteinDays = proteinDays,
        proteinPerKg = proteinPerKg.known(),
        lateDays = lateDays,
        slots = bySlot.map { EatingSlot(it.key, it.share) },
        topFoods = topFoods.map { LoggedFood(it.label, it.count, it.kcal) },
        weekdayKcal = weekdayKcal.known(),
        weekendKcal = weekendKcal.known(),
    )
