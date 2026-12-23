package com.fernandocorreia.khepri.feature.planimport.ui.components

import java.text.NumberFormat
import java.util.Locale

private const val MAX_LENGTH = 8
private const val MAX_DECIMALS = 2

/** [value] as it is edited: the language's decimal mark, no grouping, blank for none. */
internal fun numberText(value: Double?, locale: Locale): String =
    value?.let {
        NumberFormat.getNumberInstance(locale)
            .apply {
                isGroupingUsed = false
                maximumFractionDigits = MAX_DECIMALS
            }
            .format(it)
    } ?: ""

/** True for digits with one decimal mark at most. Keypads offer either mark, whatever the language. */
internal fun isNumberText(text: String): Boolean =
    text.length <= MAX_LENGTH && text.all { it in '0'..'9' || it in ".," } && text.count { it in ".," } <= 1

/** What was typed, or null when it is not a number yet. */
internal fun typedNumber(text: String): Double? = text.replace(',', '.').toDoubleOrNull()
