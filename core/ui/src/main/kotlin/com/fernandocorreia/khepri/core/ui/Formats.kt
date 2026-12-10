package com.fernandocorreia.khepri.core.ui

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The app's language, so numbers and dates follow it (pt-PT reads "1,5"), as the copy around them does. */
@Composable @ReadOnlyComposable public fun appLocale(): Locale = LocalConfiguration.current.locales[0]

/** A whole number with the language's grouping: "1,550". */
@Composable
@ReadOnlyComposable
public fun wholeNumber(value: Double): String =
    NumberFormat.getNumberInstance(appLocale()).apply { maximumFractionDigits = 0 }.format(value)

/** One decimal, always shown: "72.4", "1.0". */
@Composable
@ReadOnlyComposable
public fun oneDecimal(value: Double): String =
    NumberFormat.getNumberInstance(appLocale())
        .apply {
            minimumFractionDigits = 1
            maximumFractionDigits = 1
        }
        .format(value)

/**
 * Hours and minutes of [at] in [zone] as the device shows them, 24 h or 12 h. [zone] is the app clock's, never the
 * device default, so tests and screenshots read the same everywhere.
 */
@Composable
public fun timeOfDay(at: Instant, zone: ZoneId): String {
    val use24Hour = DateFormat.is24HourFormat(LocalContext.current)
    return clockTime(appLocale(), use24Hour).format(at.atZone(zone))
}

/** Hours and minutes as the device shows them: 24 h or 12 h, in [locale]. */
public fun clockTime(locale: Locale, use24Hour: Boolean): DateTimeFormatter =
    DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "h:mm a", locale)
