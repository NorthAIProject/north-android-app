package com.fernandocorreia.khepri.core.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import java.math.RoundingMode
import java.text.NumberFormat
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

/**
 * The text of [id] with each figure grouped as the language writes it, as iOS does: "6,200 XP". `stringResource` alone
 * writes 6200.
 */
@Composable
@ReadOnlyComposable
public fun groupedText(@StringRes id: Int, vararg figures: Int): String {
    val texts = figures.map { wholeNumber(it.toDouble()) }
    return FIGURE.replace(stringResource(id)) { texts[it.groupValues[1].toInt() - 1] }
}

private val FIGURE = Regex("%(\\d)\\\$d")
private const val MINUS_ZERO = -0.0
