package com.fernandocorreia.khepri.core.ui

import android.icu.text.RelativeDateTimeFormatter
import android.icu.text.RelativeDateTimeFormatter.AbsoluteUnit
import android.icu.text.RelativeDateTimeFormatter.Direction
import android.icu.text.RelativeDateTimeFormatter.RelativeDateTimeUnit
import android.icu.util.ULocale
import java.time.Duration
import java.time.Instant
import java.util.Locale

/**
 * How long before [now] [at] was, in words: "now", "5 minutes ago", "yesterday", "last week" (iOS
 * `.relative(presentation: .named)`). A time after [now], from a clock that runs ahead, reads "now".
 */
public fun relativeTime(at: Instant, now: Instant, locale: Locale): String {
    val formatter = RelativeDateTimeFormatter.getInstance(ULocale.forLocale(locale))
    val elapsed = Duration.between(at, now)
    val days = elapsed.toDays()
    val (count, unit) =
        when {
            elapsed < Duration.ofMinutes(1) -> return formatter.format(Direction.PLAIN, AbsoluteUnit.NOW)
            elapsed < Duration.ofHours(1) -> elapsed.toMinutes() to RelativeDateTimeUnit.MINUTE
            days < 1 -> elapsed.toHours() to RelativeDateTimeUnit.HOUR
            days < WEEK -> days to RelativeDateTimeUnit.DAY
            days < MONTH -> days / WEEK to RelativeDateTimeUnit.WEEK
            days < YEAR -> days / MONTH to RelativeDateTimeUnit.MONTH
            else -> days / YEAR to RelativeDateTimeUnit.YEAR
        }
    return formatter.format(-count.toDouble(), unit)
}

private const val WEEK = 7L
private const val MONTH = 30L
private const val YEAR = 365L
