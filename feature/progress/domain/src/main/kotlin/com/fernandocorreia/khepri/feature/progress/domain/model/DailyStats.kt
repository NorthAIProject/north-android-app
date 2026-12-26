package com.fernandocorreia.khepri.feature.progress.domain.model

import java.time.Instant
import java.time.LocalDate

data class SleepPage(
    val nights: List<Night>,
    val targetMinutes: Int,
    val avgMinutes: Int,
    /** Over the last seven nights. */
    val debtMinutes: Int,
    val nightsOnTarget: Int,
    val schedule: SleepSchedule?,
    val weekdayAvgMinutes: Int?,
    val weekendAvgMinutes: Int?,
    val stages: List<StageShare>,
) : AreaPage

data class Night(val date: LocalDate, val minutes: Int)

/** The usual times, as the server writes them, and how far each swings. Null with no times to go by. */
data class SleepSchedule(
    val bedtime: String,
    val wake: String,
    val bedtimeSpreadMinutes: Int,
    val wakeSpreadMinutes: Int,
)

/** [share] is from 0 to 1. */
data class StageShare(val stage: SleepStage, val share: Double)

/** The stages with a name here, in the order they are listed. */
enum class SleepStage {
    Deep,
    Rem,
    Core,
}

data class CardioPage(
    val sessions: Int,
    val minutes: Int,
    val distanceKm: Double,
    val kcal: Double,
    val kinds: List<ActivityShare>,
    /** Kilometres a week when any distance was logged, otherwise minutes. */
    val weekly: List<DatedAmount>,
    val runs: RunTotals?,
    val restingHeartRate: List<DatedAmount>,
    val hrv: List<DatedAmount>,
    val vo2Max: List<DatedAmount>,
    val recent: List<CardioSession>,
) : AreaPage {
    val isByDistance: Boolean
        get() = distanceKm > 0

    val isEmpty: Boolean
        get() = sessions == 0 && restingHeartRate.isEmpty()
}

data class DatedAmount(val date: LocalDate, val value: Double)

data class ActivityShare(
    val name: String,
    val sessions: Int,
    val minutes: Int,
    val distanceKm: Double,
    val rate: Rate?,
)

/** How fast, the way the activity is measured. */
sealed interface Rate {
    data class Pace(val secondsPerKm: Double) : Rate

    data class Speed(val kmh: Double) : Rate
}

/** Paces are over runs of a kilometre or more; each figure is null when no run gives it. */
data class RunTotals(
    val count: Int,
    val distanceKm: Double?,
    val longestKm: Double?,
    val avgPaceSeconds: Double?,
    val bestPaceSeconds: Double?,
    val best5kSeconds: Double?,
)

data class CardioSession(
    val name: String,
    val at: Instant,
    val minutes: Int,
    val distanceKm: Double?,
    val paceSeconds: Double?,
)

/** One activity over the last twelve months. */
data class ActivityYear(
    val name: String,
    val sessions: Int,
    val minutes: Int,
    val distanceKm: Double,
    val rate: Rate?,
    /** Measured in km/h rather than minutes a kilometre. */
    val isBySpeed: Boolean,
    val avgHeartRate: Double?,
    val climbedMetres: Double?,
    val indoor: Int,
    val outdoor: Int,
    /** Seconds a kilometre, or km/h when [isBySpeed]; a month each. */
    val monthly: List<DatedAmount>,
    /** Metres for each heartbeat, a month each. */
    val efficiency: List<DatedAmount>,
    val bests: List<PersonalBest>,
    val habit: ActivityHabit?,
)

data class PersonalBest(val label: String, val value: Double, val unit: BestUnit, val date: LocalDate)

/** What a best is counted in. [Other] reads as the bare number. */
enum class BestUnit {
    Seconds,
    Kilometres,
    KilometresPerHour,
    Metres,
    Minutes,
    Other,
}

/** The day it usually falls on, as the server names it, and the hour once there is a usual one. */
data class ActivityHabit(val day: String, val hour: Int?)

/** What the logs show moving together. */
data class PatternsPage(val days: Int, val findings: List<PatternFinding>) : AreaPage

/** Two groups of days compared; [isDuration] when their means are minutes. */
data class PatternFinding(
    val key: String,
    val title: String,
    val detail: String,
    val unit: String,
    val first: DayGroup,
    val second: DayGroup,
) {
    val isDuration: Boolean
        get() = unit == "min"
}

data class DayGroup(val label: String, val mean: Double, val days: Int)

/** How somebody eats, over the days with food logged; a goal is null when none is set. */
data class EatingHabits(
    val daysLogged: Int,
    val goalKcal: Double?,
    val onTargetDays: Int,
    val goalProteinG: Double?,
    val proteinDays: Int,
    val proteinPerKg: Double?,
    val lateDays: Int,
    val slots: List<EatingSlot>,
    val topFoods: List<LoggedFood>,
    val weekdayKcal: Double?,
    val weekendKcal: Double?,
)

/** [key] is the server's name for a part of the day; [share] is from 0 to 1. */
data class EatingSlot(val key: String, val share: Double)

data class LoggedFood(val label: String, val count: Int, val kcal: Double)
