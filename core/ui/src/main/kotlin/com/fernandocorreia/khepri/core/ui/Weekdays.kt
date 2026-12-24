package com.fernandocorreia.khepri.core.ui

import java.time.DayOfWeek
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

private const val DAYS = 7

/** A weekday the server counts from Sunday, 0, standing alone in the reader's language. */
public fun weekdayName(fromSunday: Int, locale: Locale): String =
    DayOfWeek.of((fromSunday + DAYS - 1) % DAYS + 1).getDisplayName(TextStyle.FULL_STANDALONE, locale)

/** [day] as the server counts it: from Sunday, 0. */
public fun daysFromSunday(day: DayOfWeek): Int = day.value % DAYS

/** The seven days from the one the language's calendars start with. */
public fun calendarWeek(locale: Locale): List<DayOfWeek> {
    val first = WeekFields.of(locale).firstDayOfWeek
    return List(DAYS) { first.plus(it.toLong()) }
}
