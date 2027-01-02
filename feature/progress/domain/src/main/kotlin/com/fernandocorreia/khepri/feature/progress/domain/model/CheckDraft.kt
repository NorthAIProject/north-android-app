package com.fernandocorreia.khepri.feature.progress.domain.model

import java.time.LocalDate
import kotlin.math.roundToLong

/**
 * The numbers of a new check, as typed in the person's own units: a half-written "82," stays as it is, and either
 * decimal mark reads. A blank one was not measured. [measuredOn] is null until the person picks a date: the server then
 * takes its own today, which is the day where the account lives and not always where the phone is.
 */
data class CheckDraft(
    val measuredOn: LocalDate? = null,
    val typed: Map<Measure, String> = emptyMap(),
    /** Null until one is chosen. */
    val profile: EquationProfile? = null,
) {
    val hasText: Boolean
        get() = typed.values.any { it.isNotBlank() }

    fun with(measure: Measure, text: String): CheckDraft = copy(typed = typed + (measure to text))

    /**
     * The typed numbers in metric, to a tenth. Only the fields on screen count: one typed before the equation changed,
     * and hidden since, is not read.
     */
    fun read(units: StatsUnits): CheckNumbers {
        val values = mutableMapOf<Measure, Double>()
        val problems = mutableMapOf<Measure, NumberProblem>()
        profile.layout.all.forEach { measure ->
            val text = typed[measure].orEmpty().trim().replace(',', '.')
            if (text.isEmpty()) return@forEach
            val metric = text.takeIf(NUMBER::matches)?.let { tenths(measure.metric(it.toDouble(), units)) }
            when {
                metric == null -> problems[measure] = NumberProblem.NotANumber
                metric !in measure.least..measure.most -> problems[measure] = NumberProblem.OutOfBounds
                else -> values[measure] = metric
            }
        }
        return CheckNumbers(values, problems)
    }

    private fun tenths(value: Double) = (value * TENTHS).roundToLong() / TENTHS

    private companion object {
        val NUMBER = Regex("""\d+\.?\d*|\.\d+""")
        const val TENTHS = 10.0
    }
}

/** The numbers of a check in metric, and what is wrong with the ones that could not be read. */
data class CheckNumbers(
    val values: Map<Measure, Double> = emptyMap(),
    val problems: Map<Measure, NumberProblem> = emptyMap(),
)

enum class NumberProblem {
    NotANumber,
    OutOfBounds,
}

/** Which fields a form asks for: [body] and [tape] at once, [more] when opened. */
data class CheckLayout(val body: List<Measure>, val tape: List<Measure>, val more: List<Measure>) {
    val all: List<Measure>
        get() = body + tape + more
}

/** Each equation asks for the places it measures. The rest are optional, and never all gone. */
val EquationProfile?.layout: CheckLayout
    get() {
        val body = listOf(Measure.Height, Measure.Weight)
        val limbs = listOf(Measure.Chest, Measure.Thigh, Measure.Arm)
        return when (this) {
            EquationProfile.Male -> CheckLayout(body, listOf(Measure.Waist, Measure.Neck), listOf(Measure.Hips) + limbs)
            EquationProfile.Female ->
                CheckLayout(body, listOf(Measure.Waist, Measure.NarrowWaist, Measure.Hips, Measure.Neck), limbs)
            EquationProfile.Skip,
            null -> CheckLayout(body, listOf(Measure.Waist), listOf(Measure.Hips) + limbs)
        }
    }

/**
 * What goes to the model beside the photos. It has no place for a tape measurement: the photos are read without one, or
 * the two could not be compared.
 */
data class ReadingSetup(
    val heightCm: Double?,
    val weightKg: Double?,
    val profile: EquationProfile?,
    val pose: PoseState,
)

fun CheckNumbers.setup(profile: EquationProfile?, pose: PoseState, person: CheckPerson): ReadingSetup =
    ReadingSetup(values[Measure.Height] ?: person.heightCm, values[Measure.Weight] ?: person.weightKg, profile, pose)

/** A check as it is saved. [pose] belongs to photos: with one, a check without any would move to another trend. */
data class NewCheck(
    val measuredOn: LocalDate?,
    val values: Map<Measure, Double>,
    val profile: EquationProfile?,
    val pose: PoseState? = null,
    /** What was read off its photos, to be saved with it. */
    val readingId: String? = null,
)
