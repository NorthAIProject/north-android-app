package com.fernandocorreia.khepri.feature.progress.data.remote

import com.fernandocorreia.khepri.core.api.model.StatsBestDto
import com.fernandocorreia.khepri.core.api.model.StatsCardioDto
import com.fernandocorreia.khepri.core.api.model.StatsCardioKindDto
import com.fernandocorreia.khepri.core.api.model.StatsKindDto
import com.fernandocorreia.khepri.core.api.model.StatsRunsDto
import com.fernandocorreia.khepri.core.api.model.StatsSessionDto
import com.fernandocorreia.khepri.feature.progress.domain.model.ActivityHabit
import com.fernandocorreia.khepri.feature.progress.domain.model.ActivityShare
import com.fernandocorreia.khepri.feature.progress.domain.model.ActivityYear
import com.fernandocorreia.khepri.feature.progress.domain.model.BestUnit
import com.fernandocorreia.khepri.feature.progress.domain.model.CardioPage
import com.fernandocorreia.khepri.feature.progress.domain.model.CardioSession
import com.fernandocorreia.khepri.feature.progress.domain.model.PersonalBest
import com.fernandocorreia.khepri.feature.progress.domain.model.Rate
import com.fernandocorreia.khepri.feature.progress.domain.model.RunTotals

internal fun StatsCardioDto.toCardioPage(): CardioPage =
    CardioPage(
        sessions = sessions,
        minutes = minutes,
        distanceKm = distanceKm,
        kcal = kcal,
        kinds = byKind.map { it.toActivityShare() },
        weekly = (if (distanceKm > 0) weeklyKm else weeklyMinutes).toAmounts(),
        runs = runs.toRunTotals(),
        restingHeartRate = restingHeartRate.toAmounts(),
        hrv = hrv.toAmounts(),
        vo2Max = vo2Max.toAmounts(),
        recent = recent.map { it.toCardioSession() },
    )

private fun StatsKindDto.toActivityShare(): ActivityShare =
    ActivityShare(name, sessions, minutes, distanceKm, rateOf(measure, avgPaceSeconds, avgSpeedKmh))

/** Pace or speed, whichever the activity is measured in; a speed that is missing falls back to the pace, as iOS. */
private fun rateOf(measure: String?, pace: Double?, speed: Double?): Rate? {
    val kmh = speed.known()
    return if (measure == SPEED && kmh != null) Rate.Speed(kmh) else pace.known()?.let(Rate::Pace)
}

private fun StatsRunsDto.toRunTotals(): RunTotals? =
    if (count == 0) null
    else
        RunTotals(
            count = count,
            distanceKm = distanceKm.known(),
            longestKm = longestKm.known(),
            avgPaceSeconds = avgPaceSeconds.known(),
            bestPaceSeconds = bestPaceSeconds.known(),
            best5kSeconds = best5kSeconds.known(),
        )

private fun StatsSessionDto.toCardioSession(): CardioSession =
    CardioSession(name, at, minutes, distanceKm.known(), paceSeconds.known())

internal fun StatsCardioKindDto.toActivityYear(): ActivityYear =
    ActivityYear(
        name = name,
        sessions = sessions,
        minutes = minutes,
        distanceKm = distanceKm,
        rate = rateOf(measure, avgPaceSeconds, avgSpeedKmh),
        isBySpeed = measure == SPEED,
        avgHeartRate = avgHeartRate.known(),
        climbedMetres = elevationM.known(),
        indoor = indoor,
        outdoor = outdoor,
        monthly = monthly.toAmounts(),
        efficiency = efficiency.toAmounts(),
        bests = bests.map { it.toPersonalBest() },
        habit = usualDay.takeIf { it.isNotEmpty() }?.let { ActivityHabit(it, usualHour.takeIf { hour -> hour >= 0 }) },
    )

private fun StatsBestDto.toPersonalBest(): PersonalBest = PersonalBest(label, value, unit.toBestUnit(), date)

private fun String.toBestUnit(): BestUnit =
    when (this) {
        "s" -> BestUnit.Seconds
        "km" -> BestUnit.Kilometres
        "km/h" -> BestUnit.KilometresPerHour
        "m" -> BestUnit.Metres
        "min" -> BestUnit.Minutes
        else -> BestUnit.Other
    }

private const val SPEED = "speed"
