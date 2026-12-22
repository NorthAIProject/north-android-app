package com.fernandocorreia.khepri.core.ui

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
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
 * One decimal at most, and none when it would be zero (iOS `.fractionLength(0...1)`): "132.5", "90", "1,250". Takes the
 * [locale], [appLocale] in a composable, so a chart can write its axis with it.
 */
public fun upToOneDecimal(value: Double, locale: Locale): String {
    val format =
        NumberFormat.getNumberInstance(locale).apply {
            maximumFractionDigits = 1
            roundingMode = RoundingMode.HALF_UP
        }
    val text = format.format(value)
    // A small negative number rounds to "-0".
    return if (text == format.format(MINUS_ZERO)) format.format(0.0) else text
}

/** A calendar day without its year in the language's own order: "28 Oct", "Oct 28". */
public fun dayAndMonth(date: LocalDate, locale: Locale): String = date.inPattern("dMMM", locale)

/** A calendar day with its year: "28 Oct 2026". The same as [abbreviatedDate], for a day that has no time. */
public fun abbreviatedDate(date: LocalDate, locale: Locale): String = date.inPattern("yMMMd", locale)

/** A month standing alone: "November 2026", "Novembro de 2026". */
public fun monthAndYear(month: YearMonth, locale: Locale): String =
    month.atDay(1).inPattern("yLLLL", locale).replaceFirstChar { it.titlecase(locale) }

private fun LocalDate.inPattern(skeleton: String, locale: Locale): String =
    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale).format(this)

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

/**
 * Hours and minutes as a fixed pattern, "HH:mm" or "h:mm a", in [locale]: for a column of times that must line up (the
 * timeline) and for plain JVM code. Anywhere else, [timeOfDay].
 */
public fun clockTime(locale: Locale, use24Hour: Boolean): DateTimeFormatter =
    DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "h:mm a", locale)

private const val MINUS_ZERO = -0.0
