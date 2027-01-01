package com.fernandocorreia.khepri.feature.progress.domain.model

import java.time.LocalDate

/** A result from a real scan: a dated point of its own, which moves no estimate. */
data class BodyScan(val id: String, val scannedOn: LocalDate, val method: ScanMethod, val bodyFatPct: Double)

enum class ScanMethod {
    Dexa,
    BodPod,
    Hydrostatic,
    Mri,
    /** Also any kind this build does not know. */
    Other,
}

enum class TrendMetric {
    BodyFat,
    Waist,
    Weight,
    LeanMass;

    /** Only what photos are read for depends on how someone stood; a tape and a scale do not. */
    val dependsOnPose: Boolean
        get() = this == BodyFat || this == LeanMass
}

/** One check in a trend. A plain number is a range of no width. [basis] is how it was worked out. */
data class TrendPoint(val date: LocalDate, val range: Span, val basis: String? = null)

/** The checks of one [pose]. One that says nothing about it is relaxed, as the server takes it. */
fun List<ProgressCheck>.posed(pose: PoseState): List<ProgressCheck> = filter {
    (it.pose == PoseState.Flexed) == (pose == PoseState.Flexed)
}

/** [metric] of every one of these checks that has it, oldest first, in kilograms, centimetres or percent. */
fun List<ProgressCheck>.trend(metric: TrendMetric): List<TrendPoint> =
    // The server lists the newest first, and the sort keeps the order it finds for two checks of one day.
    asReversed()
        .mapNotNull { check ->
            check.range(metric)?.let { TrendPoint(check.measuredOn, it, check.basis.takeIf { metric.dependsOnPose }) }
        }
        .sortedBy { it.date }

private fun ProgressCheck.range(metric: TrendMetric): Span? =
    when (metric) {
        TrendMetric.BodyFat -> composition?.bodyFat?.range
        TrendMetric.LeanMass -> composition?.leanKg
        TrendMetric.Waist -> values[Measure.Waist]?.let { Span(it, it) }
        // A carried weight was not read that day, so it is no point of its own.
        TrendMetric.Weight -> values[Measure.Weight]?.takeUnless { weightCarried }?.let { Span(it, it) }
    }

/** Cut where the number began to be worked out another way, so a new method never reads as a change in the body. */
fun List<TrendPoint>.stretches(): List<List<TrendPoint>> {
    val stretches = mutableListOf<MutableList<TrendPoint>>()
    forEach { point ->
        val current = stretches.lastOrNull()
        if (current != null && current.last().basis == point.basis) current += point
        else stretches += mutableListOf(point)
    }
    return stretches
}
