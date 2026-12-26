@file:Suppress("MagicNumber")

package com.fernandocorreia.khepri.core.charts

/** What the previews and screenshot tests draw; the words stand in for the caller's localised text. */
internal val sampleWeekdays: List<String> = listOf("Mon 6", "Tue 7", "Wed 8", "Thu 9", "Fri 10", "Sat 11", "Sun 12")

internal val sampleSteps: List<ChartSeries> =
    listOf(ChartSeries("Steps", listOf(8800.0, 9400.0, 0.0, 11_200.0, 7300.0, null, 10_100.0)))

internal val sampleMessages: List<ChartSeries> =
    listOf(
        ChartSeries("You", listOf(3.0, 0.0, 5.0, 2.0, 0.0, 1.0, 4.0)),
        ChartSeries("Coach", listOf(3.0, 0.0, 6.0, 2.0, 0.0, 1.0, 4.0)),
    )

internal val sampleMood: List<ChartSeries> =
    listOf(
        ChartSeries("Mood", listOf(4.0, 3.0, null, 5.0, null, 2.0, 4.0)),
        ChartSeries("Energy", listOf(3.0, 3.0, null, 4.0, null, 1.0, 5.0)),
    )

/** Seconds per kilometre, getting faster. */
internal val samplePace: List<ChartSeries> =
    listOf(ChartSeries("Pace", listOf(372.0, 366.0, 368.0, 357.0, 351.0, 349.0, 340.0)))

/** A month of days. */
internal fun sampleMonth(): Pair<List<String>, List<ChartSeries>> =
    List(30) { "${it + 1} Nov" } to listOf(ChartSeries("Hours", List(30) { 6.0 + (it * 7) % 5 * 0.6 }))
