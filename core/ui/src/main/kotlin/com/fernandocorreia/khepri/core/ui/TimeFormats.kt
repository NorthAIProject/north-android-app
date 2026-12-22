package com.fernandocorreia.khepri.core.ui

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * iOS `formatted(date: .omitted, time: .shortened)`: hours and minutes of [at] in [zone], in the language's own short
 * style ("8:15" in es) and the device's 24 h setting. [zone] is the app clock's, never the device default.
 */
@Composable
public fun timeOfDay(at: Instant, zone: ZoneId): String {
    val locale = appLocale()
    val skeleton = if (DateFormat.is24HourFormat(LocalContext.current)) "Hm" else "hm"
    return DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
        .format(at.atZone(zone))
}

/** [timeOfDay] for a wall-clock [time] with no day or zone (a quiet-hours bound, a reminder hour). */
@Composable
public fun timeOfDay(time: LocalTime): String {
    val locale = appLocale()
    val skeleton = if (DateFormat.is24HourFormat(LocalContext.current)) "Hm" else "hm"
    return DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale).format(time)
}

/**
 * Hours and minutes as a fixed pattern, "HH:mm" or "h:mm a", in [locale]: for a column of times that must line up (the
 * timeline) and for plain JVM code. Anywhere else, [timeOfDay].
 */
public fun clockTime(locale: Locale, use24Hour: Boolean): DateTimeFormatter =
    DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "h:mm a", locale)
