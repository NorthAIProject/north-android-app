package com.fernandocorreia.khepri.core.ui

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A calendar day without its year in the language's own order: "28 Oct", "Oct 28". */
public fun dayAndMonth(date: LocalDate, locale: Locale): String = date.inPattern("dMMM", locale)

/** The same with the month in full: "28 October", "October 28". */
public fun dayAndFullMonth(date: LocalDate, locale: Locale): String = date.inPattern("dMMMM", locale)

/** A calendar day named by its weekday, as a title: "Thursday, 24 Sep". */
public fun weekdayAndDate(date: LocalDate, locale: Locale): String =
    date.inPattern("EEEEdMMM", locale).replaceFirstChar { it.titlecase(locale) }

/** The same with the weekday cut short, where there is little room: "Thu, 24 Sep". */
public fun shortWeekdayAndDate(date: LocalDate, locale: Locale): String =
    date.inPattern("EEEdMMM", locale).replaceFirstChar { it.titlecase(locale) }

/** A calendar day with its year: "28 Oct 2026". The same as [abbreviatedDate], for a day that has no time. */
public fun abbreviatedDate(date: LocalDate, locale: Locale): String = date.inPattern("yMMMd", locale)

/** A calendar day in full, for a line of its own: "28 October 2026" (iOS `.long`). */
public fun longDate(date: LocalDate, locale: Locale): String = date.inPattern("yMMMMd", locale)

/** A month standing alone: "November 2026", "Novembro de 2026". */
public fun monthAndYear(month: YearMonth, locale: Locale): String =
    month.atDay(1).inPattern("yLLLL", locale).replaceFirstChar { it.titlecase(locale) }

/** A month in a chart of a year, which can hold the same month twice: "Sep 26". */
public fun monthAndShortYear(date: LocalDate, locale: Locale): String = date.inPattern("yyMMM", locale)

internal fun LocalDate.inPattern(skeleton: String, locale: Locale): String =
    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale).format(this)

/**
 * iOS `formatted(date: .abbreviated, time: .omitted)`: "20 Sep 2026" in the language's own order, the day in [zone].
 */
@Composable
public fun abbreviatedDate(at: Instant, zone: ZoneId): String {
    val locale = appLocale()
    val format =
        remember(locale) { DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "yMMMd"), locale) }
    return format.format(at.atZone(zone))
}
