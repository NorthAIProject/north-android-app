package com.fernandocorreia.khepri.feature.progress.domain.model

import java.time.LocalDate
import kotlin.math.roundToLong

/** What a progress check measures, in the order it is shown. Weight is in kilograms, the rest in centimetres. */
enum class Measure {
    Weight,
    Waist,
    Hips,
    Chest,
    Thigh,
    Arm;

    companion object {
        /** The ones photos can give an estimate of. */
        val ESTIMATED = listOf(Waist, Hips, Chest)
    }
}

/** The photos a check can hold. Front and side make a complete one; the back is optional. */
enum class Pose {
    Front,
    Side,
    Back,
}

/** A private photo: [url] opens it for two hours, [mediaId] is the photo itself. */
data class CheckPhoto(val url: String, val mediaId: String)

/** One saved check. [weightCarried] is a weight copied from the last known one, not read off a scale. */
data class ProgressCheck(
    val id: String,
    val measuredOn: LocalDate,
    val values: Map<Measure, Double>,
    val weightCarried: Boolean = false,
    val assisted: Boolean = false,
    val photos: Map<Pose, CheckPhoto> = emptyMap(),
) {
    /**
     * Each number against the check [older]. A carried weight is no reading: it shows no change and none is measured
     * from it. A number that did not move shows no change either.
     */
    fun readings(older: ProgressCheck?): List<Reading> =
        Measure.entries.mapNotNull { measure ->
            val value = values[measure] ?: return@mapNotNull null
            val carried = measure.isCarriedIn(this)
            val was = older?.takeUnless { carried || measure.isCarriedIn(it) }?.values?.get(measure)
            Reading(measure, value, was?.let { oneDecimal(value - it) }?.takeIf { it != 0.0 }, carried)
        }

    private fun Measure.isCarriedIn(check: ProgressCheck) = this == Measure.Weight && check.weightCarried

    private fun oneDecimal(value: Double) = (value * TENTHS).roundToLong() / TENTHS

    private companion object {
        const val TENTHS = 10.0
    }
}

data class Reading(val measure: Measure, val value: Double, val change: Double?, val carried: Boolean)

enum class Cadence {
    Weekly,
    Biweekly,
    Monthly,
}

/** When the next check is asked for; [cadence] is null when nothing is. */
data class CheckReminder(val cadence: Cadence? = null, val next: LocalDate? = null, val due: Boolean = false)

/** What a model saw change between the first check with photos and the latest. An observation, not a measurement. */
data class CheckComparison(
    val from: LocalDate,
    val to: LocalDate,
    val summary: String,
    val clarity: Clarity,
    val limits: String?,
    val provider: String,
    /** A newer check with photos came since. */
    val stale: Boolean,
)

/** The checks, newest first, and what goes with them. */
data class ProgressChecks(
    val checks: List<ProgressCheck>,
    val reminder: CheckReminder,
    val comparison: CheckComparison? = null,
    val canCompare: Boolean = false,
) {
    /** The newest photo of each pose, whichever check it is in. */
    val lastPhotos: Map<Pose, CheckPhoto>
        get() = Pose.entries.mapNotNull { pose -> newest(pose)?.let { pose to it } }.toMap()

    /** Each check with its numbers against the one before it in time. */
    val history: List<Pair<ProgressCheck, List<Reading>>>
        get() = checks.mapIndexed { index, check -> check to check.readings(checks.getOrNull(index + 1)) }

    private fun newest(pose: Pose) = checks.firstNotNullOfOrNull { it.photos[pose] }
}

/** Who would read the photos, named before any is sent. [own] is the person's own key. */
data class PhotoReader(val provider: String, val own: Boolean)

/** What was read off the photos; a measure they did not show is not there. */
data class PhotoEstimate(val values: Map<Measure, Double>, val clarity: Clarity, val notes: String)
