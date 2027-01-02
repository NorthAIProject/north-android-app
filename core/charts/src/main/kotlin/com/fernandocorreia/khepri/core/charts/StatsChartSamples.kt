package com.fernandocorreia.khepri.core.charts

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The first day the previews and screenshot tests draw; their words stand in for the caller's localised text. */
internal val SAMPLE_START: LocalDate = LocalDate.of(2026, 10, 23)

internal val SAMPLE_MONDAY: LocalDate = LocalDate.of(2026, 10, 26)
private const val EDITED_DAY = 5L
private const val NEW_PLAN_DAY = 26L

private val dayFormat = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

internal val sampleDateLabel: (LocalDate) -> String = { it.format(dayFormat) }

internal val sampleValueLabel: (Double) -> String = { value ->
    if (value % 1.0 == 0.0) value.toLong().toString() else String.format(Locale.ENGLISH, "%.1f", value)
}

/** Nine sessions over four weeks, climbing, with a record on four of them. */
internal fun sampleLift(): List<MarkedPoint> {
    val days = longArrayOf(0, 4, 7, 11, 14, 18, 21, 25, 28)
    val kilos = doubleArrayOf(135.8, 135.2, 136.9, 136.4, 137.9, 137.1, 139.0, 138.2, 140.0)
    val records = setOf(0L, 7L, 14L, 28L)
    return days.zip(kilos.toList()).map { (day, kilo) -> MarkedPoint(SAMPLE_START.plusDays(day), kilo, day in records) }
}

internal fun sampleRules(): List<DateRule> =
    listOf(
        DateRule(SAMPLE_START.plusDays(EDITED_DAY), "Edited"),
        DateRule(SAMPLE_START.plusDays(NEW_PLAN_DAY), "New plan"),
    )

/** Weigh-ins every other day, noisy, and the trend under them. */
internal fun sampleWeighIns(): List<DatedValue> {
    val kilos =
        doubleArrayOf(
            81.25,
            81.35,
            81.35,
            81.4,
            80.7,
            80.75,
            80.8,
            80.9,
            80.85,
            80.9,
            80.2,
            80.25,
            80.3,
            80.35,
            80.4,
            79.7,
        )
    return kilos.mapIndexed { i, kilo -> DatedValue(SAMPLE_START.plusDays(2L * i), kilo) }
}

internal fun sampleWeightTrend(): List<MarkedPoint> {
    val kilos =
        doubleArrayOf(
            82.06,
            81.99,
            81.93,
            81.87,
            81.76,
            81.66,
            81.57,
            81.5,
            81.44,
            81.38,
            81.27,
            81.16,
            81.08,
            81.0,
            80.94,
            80.82,
        )
    return kilos.mapIndexed { i, kilo -> MarkedPoint(SAMPLE_START.plusDays(2L * i), kilo) }
}

/** Body fat worked out from the tape until the second stretch, where photos came in. */
internal val sampleStretches: List<List<DatedRange>> =
    listOf(
        listOf(
            DatedRange(SAMPLE_START, low = 18.0, mid = 21.0, high = 24.0),
            DatedRange(SAMPLE_START.plusDays(28), low = 17.0, mid = 20.0, high = 23.0),
            DatedRange(SAMPLE_START.plusDays(56), low = 16.0, mid = 19.0, high = 22.0),
        ),
        listOf(
            DatedRange(SAMPLE_START.plusDays(84), low = 15.0, mid = 17.0, high = 19.0),
            DatedRange(SAMPLE_START.plusDays(112), low = 14.0, mid = 16.0, high = 18.0),
        ),
    )

internal val sampleReadings: List<DatedValue> =
    listOf(DatedValue(SAMPLE_START.plusDays(50), 20.5), DatedValue(SAMPLE_START.plusDays(112), 17.2))
