package com.fernandocorreia.khepri.feature.today.ui.myday

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R

/** "7h 13m" or "45m". */
@Composable
@ReadOnlyComposable
internal fun durationText(minutes: Int): String =
    when (val text = duration(minutes)) {
        is DurationText.HoursMinutes -> stringResource(R.string.x_h_x_m, text.hours, text.minutes)
        is DurationText.Minutes -> stringResource(R.string.x_m, text.minutes)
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
