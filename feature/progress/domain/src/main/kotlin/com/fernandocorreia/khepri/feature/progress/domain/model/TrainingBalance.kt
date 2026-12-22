package com.fernandocorreia.khepri.feature.progress.domain.model

import java.time.LocalDate

/**
 * `GET /training-stats/balance`: sets per muscle against the plan for each week, oldest first, the two pairs, and
 * weekly load. The last week is always the running one; the device's clock is never asked which week is running. [read]
 * describes the last finished week, whichever week is shown. Fetched live, never stored.
 */
data class TrainingBalance(
    val units: StatsUnits,
    val weeks: List<BalanceWeek>,
    val pairs: List<BalancePair>,
    val load: WeeklyLoad,
    val unmappedSets: Int,
    val state: StatsState,
    val needs: List<StatsNeed>,
    val read: String,
) {
    /** The week still in progress, or null when no week was sent. */
    val runningWeek: BalanceWeek?
        get() = weeks.lastOrNull()

    /** The week before the running one, or null when only the running week was sent. */
    val lastFinishedWeek: BalanceWeek?
        get() = weeks.dropLast(1).lastOrNull()

    /** The week shown first: the last finished one, or the running week when it is the only one. */
    val defaultWeek: BalanceWeek?
        get() = lastFinishedWeek ?: runningWeek

    fun isRunning(week: BalanceWeek): Boolean = week == runningWeek
}

/** [weekStart] is the week's Monday in the person's zone. Every week lists the same muscles in the same order. */
data class BalanceWeek(val weekStart: LocalDate, val muscles: List<MuscleDose>) {
    /** The muscles worth a row: trained, planned, or trained the week before. */
    val shownMuscles: List<MuscleDose>
        get() = muscles.filter { it.sets > 0 || it.previousSets > 0 || it.band != null }
}

/**
 * One muscle in one week. Sets are fractional: a set counts 1 toward a muscle its exercise drives and 0.4 toward one
 * that assists. [planned] and its bounds are null in a week with no plan, and [planned] is 0 when the plan asked
 * nothing of the muscle.
 */
data class MuscleDose(
    val muscle: String,
    val label: String,
    val sets: Double,
    val planned: Double?,
    val plannedLow: Double?,
    val plannedHigh: Double?,
    val previousSets: Double,
) {
    /** The plan's range, only when the plan asked something of the muscle: there is no range around nothing. */
    val band: DoseBand?
        get() =
            if (planned == null || planned <= 0 || plannedLow == null) null
            else plannedHigh?.let { DoseBand(plannedLow, it) }

    /** True when the week had a plan and it asked nothing of this muscle. */
    val isOutsidePlan: Boolean
        get() = planned != null && planned <= 0
}

data class DoseBand(val low: Double, val high: Double)

/** Two sides of the body over the weeks returned. [key] is an open string (`push_pull`, `upper_lower`). */
data class BalancePair(val key: String, val a: PairSide, val b: PairSide, val read: String)

data class PairSide(val key: String, val label: String, val sets: Int)

/** Working sets per week against the person's own usual week. [weekly] is sent whatever the [state]. */
data class WeeklyLoad(
    val state: StatsState,
    val needs: List<StatsNeed>,
    val weekly: List<LoadWeek>,
    val position: LoadPosition,
    val read: String,
) {
    /**
     * The weeks that have a usual week to compare with: finished ones only, because the usual is a daily average and in
     * the running week it jumps right after a session, and only where it is above 0, which means a set had been logged
     * by then.
     */
    val usualWeeks: List<LoadWeek>
        get() = weekly.dropLast(1).filter { it.baseline > 0 }
}

/** [baseline] is a usual week's sets at the end of this week; 0 before the first set. */
data class LoadWeek(val weekStart: LocalDate, val sets: Int, val baseline: Double)

/** The last finished week against its usual. [None] when there is too little to say, or the word is not known. */
enum class LoadPosition {
    Below,
    Steady,
    Above,
    None,
}
