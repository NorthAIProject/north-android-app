package com.fernandocorreia.khepri.feature.progress.domain.model

/** How each part of life is going over one window, in the server's words. */
data class InsightsSummary(
    val range: InsightsRange,
    val scores: List<AreaScore>,
    val pinned: List<PinnedNumber>,
    val highlights: List<String>,
    val onTrack: Int,
    /** How many areas had enough logged to judge. */
    val judged: Int,
    val isEmpty: Boolean,
)

/** The window an answer covers and the ones that can be asked for. */
data class InsightsRange(val key: String, val label: String, val options: List<InsightsWindow>)

data class InsightsWindow(val key: String, val label: String)

/** One area's score out of 100; without [hasData] the points and the verdict mean nothing. */
data class AreaScore(
    val key: String,
    val label: String,
    val points: Int,
    val verdict: String,
    val reason: String,
    val hasData: Boolean,
)

/** A number worth watching. [metricKey] opens its page; [change] is null with no window before to compare. */
data class PinnedNumber(
    val label: String,
    val value: String,
    val note: String,
    val change: Change?,
    val metricKey: String?,
    val recent: List<Double>,
)

/** How far a number moved: [direction] is negative, zero or positive, [pct] never negative. */
data class Change(val direction: Int, val pct: Double)

/** One metric the phone's health data feeds. The list is the server's, so a new [key] still has a row. */
data class HealthMetric(
    val key: String,
    val label: String,
    val latest: String,
    val recent: List<Double>,
    val usual: UsualState?,
)

/** Where a day sits against the person's last four weeks. A state this build does not know is left unsaid. */
enum class UsualState {
    Above,
    Below,
    Usual,
}

/** Today's recovery, from readings fresh enough to say one. */
data class Recovery(val points: Int, val label: String, val isStrained: Boolean, val signals: List<RecoverySignal>)

data class RecoverySignal(val key: String, val label: String, val latest: String, val usual: UsualState?)

/** Values over the server's own labels, oldest first. */
data class LabelledChart(val labels: List<String>, val series: List<LabelledSeries>)

data class LabelledSeries(val label: String, val values: List<Double>)

/** One metric over a window. */
data class MetricDetail(
    val label: String,
    val rangeLabel: String,
    val headline: String,
    /** "Up 6%", or null with no window before to compare. */
    val trend: String?,
    val note: String,
    /** Null when nothing was logged. */
    val chart: LabelledChart?,
    val usual: UsualBand?,
    val comparison: Comparison?,
    val highlights: List<String>,
    /** The number comes from the phone's health data, so an empty window may mean it is not connected. */
    val isFromHealth: Boolean,
)

/** A typical day's swing around the usual, never under zero, and the server's sentence about it. */
data class UsualBand(val low: Double, val high: Double, val text: String)

/** This window beside the one before; each share is out of 100 of the larger. */
data class Comparison(val current: ComparedWindow, val prior: ComparedWindow)

data class ComparedWindow(val label: String, val value: String, val pct: Int)

/** Each area week by week, and what the person chose to focus on this week. */
data class AreasByWeek(val areas: List<AreaWeeks>, val focus: List<String>)

/** [points] is this week's score, null when too little is logged; so is a week in [weeks], oldest first. */
data class AreaWeeks(val key: String, val label: String, val points: Int?, val verdict: String, val weeks: List<Int?>)
