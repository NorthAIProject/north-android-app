package com.fernandocorreia.khepri.core.ui.fitness

import com.fernandocorreia.khepri.core.ui.upToOneDecimal
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/** "325", "6.5k", "10k", "30.9k", with the language's decimal mark: "6,5k" (iOS `FitnessFormat.compact`). */
public fun compactNumber(value: Double, locale: Locale): String =
    if (abs(value) < THOUSAND) upToOneDecimal(value.roundToLong().toDouble(), locale)
    else upToOneDecimal((value / HUNDRED).roundToLong() / TEN, locale) + "k"

/** "+2.8k", "-1.6k", "+325", "0". */
public fun signedNumber(value: Double, locale: Locale): String {
    val whole = value.roundToLong().toDouble()
    return when {
        whole > 0 -> "+" + compactNumber(whole, locale)
        whole < 0 -> "-" + compactNumber(-whole, locale)
        else -> "0"
    }
}

private const val THOUSAND = 1000
private const val HUNDRED = 100
private const val TEN = 10.0
