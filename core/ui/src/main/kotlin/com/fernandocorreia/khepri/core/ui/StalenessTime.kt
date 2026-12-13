package com.fernandocorreia.khepri.core.ui

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * When [fetchedAt] was, as short as it can be read: the time on [today], the weekday and time within the last week, the
 * date and time before that. 24 h or 12 h as the device is set.
 */
public fun stalenessTime(
    fetchedAt: Instant,
    today: LocalDate,
    zone: ZoneId,
    locale: Locale,
    use24Hour: Boolean,
): String {
    val at = fetchedAt.atZone(zone)
    val time = clockTime(locale, use24Hour).format(at)
    val daysAgo = ChronoUnit.DAYS.between(at.toLocalDate(), today)
    val day =
        when {
            daysAgo <= 0 -> null
            daysAgo < WEEK -> DateTimeFormatter.ofPattern("EEE", locale).format(at)
            else -> DateTimeFormatter.ofPattern("d MMM", locale).format(at)
        }
    return listOfNotNull(day, time).joinToString(" ")
}

private const val WEEK = 7
