package com.fernandocorreia.khepri.feature.progress.domain.model

import kotlin.math.roundToInt

/** From [low] to [high]. Body fat is only ever one of these, never a single number. */
data class Span(val low: Double, val high: Double) {
    val middle: Double
        get() = (low + high) / 2

    /** In whole numbers, each rounded as the server rounds them. */
    val whole: IntRange
        get() = low.roundToInt()..high.roundToInt()
}

/** Which tape equation a check uses: each was made for other bodies and measures other places. */
enum class EquationProfile {
    Male,
    Female,
    /** No tape estimate is wanted. */
    Skip,
}

/** How someone stood for the photos. Flexed ones read leaner, so the two never share a trend. */
enum class PoseState {
    Relaxed,
    Flexed,
}

/** Why there is no body fat for a person. */
enum class AgeGate {
    /** No date of birth is known. */
    BirthDate,
    Under18,
}

enum class BmiBand {
    Underweight,
    Healthy,
    Overweight,
    Obese,
}

enum class FatSource {
    Tape,
    Photo,
    Hybrid,
}

enum class FatConfidence {
    Low,
    Moderate,
    ModerateHigh,
    TapeOnly,
}

/**
 * The server's range. [agrees] says whether the tape and the photos point the same way, null when there is only one of
 * them. A word this build does not know is null, and nothing is said about it.
 */
data class BodyFat(
    val range: Span,
    val source: FatSource? = null,
    val confidence: FatConfidence? = null,
    val agrees: Boolean? = null,
)

/** What the server worked out from a check's numbers; what it could not is null. */
data class BodyComposition(
    val bmi: Double? = null,
    val bmiBand: BmiBand? = null,
    val waistToHeight: Double? = null,
    /** The tape's own answer: a mark beside the range, never a result of its own. */
    val tapePct: Double? = null,
    val bodyFat: BodyFat? = null,
    val leanKg: Span? = null,
    val ffmi: Span? = null,
    /** The body fat the "weight at" slider covers; null when the slider is not for this person. */
    val targetPct: Span? = null,
    val ageGate: AgeGate? = null,
)

/** Light that changes what photos seem to show; plain light is not worth a word. */
enum class Lighting {
    HarshDownlight,
    Backlit,
    Dim,
}

/** What the photos alone said, kept with a check. The photos themselves are not in it. */
data class PhotoReading(
    val id: String,
    val range: Span,
    val lighting: Lighting? = null,
    val cues: List<String> = emptyList(),
    val doubts: List<String> = emptyList(),
    val provider: String = "",
)

/** What someone with this much lean mass would weigh at [pct] body fat, if only fat changed. */
fun Span.weightAt(pct: Int): Span {
    val keep = 1 - pct / PERCENT
    return Span(low / keep, high / keep)
}

/**
 * The "weight at" slider. It starts at the person's own estimate, so the app never picks a goal, and stretches to it
 * when that is outside the [usual] range.
 */
data class TargetScale(val usual: Span, val start: Int) {
    val range: IntRange = minOf(usual.low.roundToInt(), start)..maxOf(usual.high.roundToInt(), start)

    /** Near the lowest of the usual range, where a professional should have a say. */
    fun isLow(pct: Int): Boolean = pct <= usual.low + LOW_MARGIN

    private companion object {
        const val LOW_MARGIN = 2
    }
}

/** Null when the server left the slider out, or there is nothing to start it from. */
val BodyComposition.target: TargetScale?
    get() {
        val own = bodyFat?.takeIf { leanKg != null }
        return if (targetPct == null || own == null) null else TargetScale(targetPct, own.range.middle.roundToInt())
    }

private const val PERCENT = 100.0
