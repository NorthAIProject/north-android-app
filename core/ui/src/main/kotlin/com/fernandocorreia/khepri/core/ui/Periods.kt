package com.fernandocorreia.khepri.core.ui

import android.icu.text.DateIntervalFormat
import android.icu.util.DateInterval
import android.icu.util.TimeZone
import android.icu.util.ULocale
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.Locale

/** A calendar day with its weekday, for a line of its own: "Wednesday, 14 October 2026" (iOS `.complete`). */
public fun completeDate(date: LocalDate, locale: Locale): String =
    date.inPattern("yMMMMEEEEd", locale).replaceFirstChar { it.titlecase(locale) }

/** Two days, both included, said once where they agree: "5 – 11 Oct" (iOS `.interval.day().month(.abbreviated)`). */
public fun daySpan(from: LocalDate, until: LocalDate, locale: Locale): String {
    fun noon(day: LocalDate) = day.atTime(LocalTime.NOON).toInstant(ZoneOffset.UTC).toEpochMilli()
    return DateIntervalFormat.getInstance("dMMM", ULocale.forLocale(locale))
        .apply { timeZone = TimeZone.getTimeZone("UTC") }
        .format(DateInterval(noon(from), noon(until)))
}
