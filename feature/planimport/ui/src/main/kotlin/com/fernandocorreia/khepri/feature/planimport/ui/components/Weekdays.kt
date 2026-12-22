package com.fernandocorreia.khepri.feature.planimport.ui.components

import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

private const val DAYS = 7

/** A weekday the server counts from Sunday, 0, standing alone in the reader's language. */
internal fun weekdayName(fromSunday: Int, locale: Locale): String =
    DayOfWeek.of((fromSunday + DAYS - 1) % DAYS + 1).getDisplayName(TextStyle.FULL_STANDALONE, locale)
