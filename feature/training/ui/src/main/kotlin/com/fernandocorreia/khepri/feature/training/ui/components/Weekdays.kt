package com.fernandocorreia.khepri.feature.training.ui.components

import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

/**
 * A weekday the server names in English, in the reader's language: "Segunda-feira". One it does not know, as it came.
 */
internal fun weekdayName(weekday: String, locale: Locale): String =
    dayOf(weekday)?.getDisplayName(TextStyle.FULL_STANDALONE, locale)?.replaceFirstChar { it.titlecase(locale) }
        ?: weekday

/** The letter a calendar heads the day with: "S" for Segunda-feira. */
internal fun weekdayInitial(weekday: String, locale: Locale): String =
    (dayOf(weekday)?.getDisplayName(TextStyle.NARROW_STANDALONE, locale) ?: weekday.take(1)).uppercase(locale)

private fun dayOf(weekday: String): DayOfWeek? =
    DayOfWeek.entries.firstOrNull { it.name.equals(weekday.trim(), ignoreCase = true) }
