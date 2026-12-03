package com.fernandocorreia.khepri.feature.today.ui.myday

import android.text.format.DateFormat
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.today.ui.components.clockTime
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/** The app's language, so numbers follow it (pt-PT reads "1,5"), as the copy around them does. */
@Composable @ReadOnlyComposable internal fun dayLocale(): Locale = LocalConfiguration.current.locales[0]

/** "7h 13m" or "45m". */
@Composable
@ReadOnlyComposable
internal fun durationText(minutes: Int): String =
    when (val text = duration(minutes)) {
        is DurationText.HoursMinutes -> stringResource(R.string.x_h_x_m, text.hours, text.minutes)
        is DurationText.Minutes -> stringResource(R.string.x_m, text.minutes)
    }

/** A whole number with the language's grouping: "1,550". */
@Composable
@ReadOnlyComposable
internal fun wholeNumber(value: Double): String =
    NumberFormat.getNumberInstance(dayLocale()).apply { maximumFractionDigits = 0 }.format(value)

/** One decimal, always shown: "72.4", "1.0". */
@Composable
@ReadOnlyComposable
internal fun oneDecimal(value: Double): String =
    NumberFormat.getNumberInstance(dayLocale())
        .apply {
            minimumFractionDigits = 1
            maximumFractionDigits = 1
        }
        .format(value)

/** Hours and minutes of [at] in [zone] as the device shows them, 24 h or 12 h. */
@Composable
internal fun timeOfDay(at: Instant, zone: ZoneId): String {
    val use24Hour = DateFormat.is24HourFormat(LocalContext.current)
    return clockTime(dayLocale(), use24Hour).format(at.atZone(zone))
}

/** A big number with a smaller, quiet unit after it: "45 min", "1/2". */
@Composable
internal fun withUnit(value: String, unit: String) = buildAnnotatedString {
    append(value)
    withStyle(
        SpanStyle(fontSize = MaterialTheme.typography.bodyMedium.fontSize, color = KhepriTheme.colors.mutedForeground)
    ) {
        append(unit)
    }
}

/** A quiet small label before a value: "BMI 22.9". */
@Composable
internal fun withLabel(label: String, value: String) = buildAnnotatedString {
    withStyle(
        SpanStyle(fontSize = MaterialTheme.typography.bodyMedium.fontSize, color = KhepriTheme.colors.mutedForeground)
    ) {
        append(label)
    }
    append(value)
}

@Composable
internal fun Quiet(text: String, modifier: Modifier = Modifier, small: Boolean = false, lines: Int = Int.MAX_VALUE) {
    Text(
        text,
        modifier = modifier,
        style = if (small) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
        color = KhepriTheme.colors.mutedForeground,
        maxLines = lines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** "4/5": a rating out of five, as iOS writes it. */
internal fun outOfFive(rating: Int): String = "$rating/5"

/** The value shown where there is none. An en dash, never iOS's em dash. */
internal const val NO_VALUE = "–"
