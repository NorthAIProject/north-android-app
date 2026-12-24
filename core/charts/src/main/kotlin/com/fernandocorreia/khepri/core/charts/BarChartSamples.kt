package com.fernandocorreia.khepri.core.charts

/** A week of sets per muscle: inside the band, below it, above it, outside the plan, and one with no plan. */
internal fun sampleBandRows(): List<BandBarRow> =
    listOf(
        bandRow("Quads", sets = 4.0, low = 3.2, high = 4.8, previous = 2.0),
        bandRow("Glutes", sets = 4.6, low = 3.7, high = 5.5, previous = 2.8),
        bandRow("Delts", sets = 0.0, low = 1.3, high = 1.9, previous = 0.8),
        bandRow("Biceps", sets = 2.4, low = 1.0, high = 1.4, previous = 0.8),
        BandBarRow(
            "Calves",
            1.0,
            "1 · not in the plan",
            "Calves. Sets done: 1. Not in the plan. Week before: 0",
            previous = 0.0,
        ),
        BandBarRow("Abs", 2.0, "2", "Abs. Sets done: 2. Week before: 3", previous = 3.0),
    )

private fun bandRow(label: String, sets: Double, low: Double, high: Double, previous: Double): BandBarRow {
    val range = "plan ${sampleValueLabel(low)}–${sampleValueLabel(high)}"
    return BandBarRow(
        label = label,
        value = sets,
        valueText = "${sampleValueLabel(sets)} · $range",
        description =
            "$label. Sets done: ${sampleValueLabel(sets)}. $range. Week before: ${sampleValueLabel(previous)}",
        band = ValueBand(low, high),
        previous = previous,
    )
}

/** Eight weeks of a plan: a week before it, weeks on target, a short week, and the running week half done. */
internal fun samplePlanWeeks(): List<WeekColumn> {
    val sessions = listOf(0 to 0, 1 to 1, 2 to 2, 3 to 3, 3 to 1, 3 to 3, 2 to 2, 3 to 1)
    return sessions.mapIndexed { i, (planned, done) ->
        WeekColumn(sampleWeekLabel(i, sessions.size), planned, done)
    }
}

/** Eight weeks of working sets against a usual week that starts once sets were logged and stops before this week. */
internal fun sampleLoadWeeks(): List<WeekLoad> {
    val sets = doubleArrayOf(0.0, 7.0, 8.0, 17.0, 14.0, 12.0, 17.0, 9.0)
    val usual = listOf(null, 4.2, 6.1, 9.8, 11.2, 11.6, 13.5, null)
    return sets.mapIndexed { i, value -> WeekLoad(sampleWeekLabel(i, sets.size), value, usual[i]) }
}

/** The week's Monday, with the running week named. */
internal fun sampleWeekLabel(index: Int, count: Int): String =
    if (index == count - 1) "This week" else sampleDateLabel(SAMPLE_MONDAY.minusWeeks((count - 1 - index).toLong()))

/** Where the sample plan changed, in weeks from the first. */
internal fun samplePlanRules(): List<Float> = listOf(FIRST_CHANGE, SECOND_CHANGE)

private const val FIRST_CHANGE = 1.3f
private const val SECOND_CHANGE = 4.3f

internal fun samplePush(): PairedBar = PairedBar("Push", value = 24.0, valueText = "24 sets")

internal fun samplePull(): PairedBar = PairedBar("Pull", value = 19.0, valueText = "19 sets")

/** A week of water: two days with none, one far over the others. */
internal fun sampleDays(): List<DayBar> {
    val water = doubleArrayOf(2100.0, 0.0, 1750.0, 3200.0, 0.0, 900.0, 1250.0)
    return listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").zip(water.toList()) { day, ml ->
        DayBar(day, ml, sampleValueLabel(ml))
    }
}
