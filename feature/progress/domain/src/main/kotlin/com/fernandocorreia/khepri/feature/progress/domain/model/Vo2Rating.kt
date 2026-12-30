package com.fernandocorreia.khepri.feature.progress.domain.model

import java.time.LocalDate
import java.time.Period

/** Where a VO2 max sits for a person's age and sex: the Cooper Institute's bands in four steps, as on iOS. */
enum class Vo2Rating {
    Poor,
    Fair,
    Good,
    Excellent,
}

/** An [age] that is not known counts as 35, and without a [sex] the bounds are halfway between the two. */
fun vo2Rating(value: Double, age: Int?, sex: String?): Vo2Rating {
    val band = AGES.count { (age ?: UNKNOWN_AGE) >= it }
    val male = MALE_FAIR[band]
    val female = FEMALE_FAIR[band]
    val fair =
        when (sex?.lowercase()) {
            "male" -> male
            "female" -> female
            else -> (male + female) / 2
        }
    return when {
        value < fair -> Vo2Rating.Poor
        value < fair + STEP -> Vo2Rating.Fair
        value < fair + 2 * STEP -> Vo2Rating.Good
        else -> Vo2Rating.Excellent
    }
}

/** Whole years on [today]; null without a birthday. */
fun FitnessBody.age(today: LocalDate): Int? = born?.let { Period.between(it, today).years }

private const val UNKNOWN_AGE = 35
private val AGES = listOf(30, 40, 50, 60)

/** The lower bound of Fair by age band; Good and Excellent start [STEP] and twice that above it. */
private val MALE_FAIR = listOf(38.0, 36.0, 34.0, 31.0, 28.0)
private val FEMALE_FAIR = listOf(32.0, 30.0, 28.0, 25.0, 22.0)
private const val STEP = 4.0
