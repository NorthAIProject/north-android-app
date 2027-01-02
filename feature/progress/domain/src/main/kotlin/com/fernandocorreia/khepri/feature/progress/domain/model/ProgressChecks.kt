package com.fernandocorreia.khepri.feature.progress.domain.model

import java.time.LocalDate
import kotlin.math.roundToLong

/** The photos a check can hold. Front and side make a complete one; the back is optional. */
enum class Pose {
    Front,
    Side,
    Back,
}

/** A private photo: [url] opens it for two hours, [mediaId] is the photo itself. */
data class CheckPhoto(val url: String, val mediaId: String)

/**
 * One saved check. [weightCarried] is a weight copied from the last known one, not read off a scale. [assisted] is an
 * older check whose numbers began as a guess from photos. [basis] is how its body fat was worked out, for a trend to
 * break where that changes; it is not for reading.
 */
data class ProgressCheck(
    val id: String,
    val measuredOn: LocalDate,
    val values: Map<Measure, Double>,
    val weightCarried: Boolean = false,
    val assisted: Boolean = false,
    val photos: Map<Pose, CheckPhoto> = emptyMap(),
    val profile: EquationProfile? = null,
    val pose: PoseState? = null,
    val composition: BodyComposition? = null,
    val reading: PhotoReading? = null,
    val basis: String? = null,
) {
    /**
     * Each number against the check [older], both in [units]. A carried weight is no reading: it shows no change and
     * none is measured from it. A number that did not move shows no change either.
     */
    fun readings(older: ProgressCheck?, units: StatsUnits): List<Reading> =
        Measure.entries.mapNotNull { measure ->
            val value = values[measure] ?: return@mapNotNull null
            val carried = measure.isCarriedIn(this)
            val was = older?.takeUnless { carried || measure.isCarriedIn(it) }?.values?.get(measure)
            val change = was?.let { oneDecimal(measure.shown(value, units) - measure.shown(it, units)) }
            Reading(measure, measure.shown(value, units), change?.takeIf { it != 0.0 }, carried)
        }

    private fun Measure.isCarriedIn(check: ProgressCheck) = this == Measure.Weight && check.weightCarried

    private fun oneDecimal(value: Double) = (value * TENTHS).roundToLong() / TENTHS

    private companion object {
        const val TENTHS = 10.0
    }
}

/** A number of a check in the person's units, and how it moved. */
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

    /** The equation used last time; null when none of the checks says. */
    val lastProfile: EquationProfile?
        get() = checks.firstNotNullOfOrNull { it.profile }

    /** Each check with its numbers, in [units], against the one before it in time. */
    fun history(units: StatsUnits): List<Pair<ProgressCheck, List<Reading>>> = checks.mapIndexed { index, check ->
        check to check.readings(checks.getOrNull(index + 1), units)
    }

    private fun newest(pose: Pose) = checks.firstNotNullOfOrNull { it.photos[pose] }
}

/**
 * Who would read the photos, named before any is sent. [own] is the person's own key. [readsBodyFat] is false where the
 * photos can only be compared.
 */
data class PhotoReader(val provider: String, val own: Boolean, val readsBodyFat: Boolean = false)

/** The answer to photos sent for a reading: one that can be saved with a check, or why there is none. */
sealed interface ReadingAnswer {
    data class Read(val id: String) : ReadingAnswer

    /** Nothing was guessed. [reasons] may be empty; [tips] are the server's, in the person's language. */
    data class Refused(val reasons: Set<PhotoRefusal>, val tips: List<String>) : ReadingAnswer
}

enum class PhotoRefusal {
    TooDark,
    Overexposed,
    Blurry,
    LooseClothing,
    TorsoObscured,
    ExtremeAngle,
    MultipleSubjects,
    NonAdultOrUncertain,
    NotBodyPhoto,
    /** Also any reason this build does not know. */
    Other,
}
