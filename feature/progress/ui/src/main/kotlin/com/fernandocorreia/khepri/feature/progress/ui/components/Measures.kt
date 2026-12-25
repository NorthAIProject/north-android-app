package com.fernandocorreia.khepri.feature.progress.ui.components

import android.icu.text.CompactDecimalFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.oneDecimal
import com.fernandocorreia.khepri.core.ui.wholeNumber
import com.fernandocorreia.khepri.feature.progress.domain.model.Rate
import java.util.Locale
import kotlin.math.roundToInt

/** "7.3 h". */
@Composable
internal fun hoursText(minutes: Double): String =
    stringResource(R.string.x_x_4, oneDecimal(minutes / MINUTES_PER_HOUR), stringResource(R.string.h))

/** "1 day", "9 days". */
@Composable
internal fun daysText(days: Int): String =
    if (days == 1) stringResource(R.string.text_1_day) else stringResource(R.string.x_days, days)

/** "1,240 kcal". */
@Composable
internal fun kcalText(kcal: Double): String =
    stringResource(R.string.x_x_4, wholeNumber(kcal), stringResource(R.string.kcal))

/** "21.1 km". */
@Composable internal fun kmText(km: Double): String = stringResource(R.string.x_km, oneDecimal(km))

/** "5:48 /km". */
@Composable
internal fun paceText(secondsPerKm: Double): String = stringResource(R.string.value_pace, clockText(secondsPerKm))

/** Pace or speed, whichever the activity is measured in. */
@Composable
internal fun rateText(rate: Rate): String =
    when (rate) {
        is Rate.Pace -> paceText(rate.secondsPerKm)
        is Rate.Speed -> stringResource(R.string.x_x_4, oneDecimal(rate.kmh), stringResource(R.string.km_h))
    }

/** "48%" of a share from 0 to 1. */
@Composable
internal fun shareText(share: Double): String = stringResource(R.string.x_x_10, (share * PERCENT).roundToInt())

/** "5:48", or "1:02:09" from an hour on: a race time, or a pace without its unit. */
internal fun clockText(seconds: Double): String {
    val whole = seconds.roundToInt()
    val hours = whole / SECONDS_PER_HOUR
    val minutes = whole % SECONDS_PER_HOUR / SECONDS_PER_MINUTE
    val rest = whole % SECONDS_PER_MINUTE
    return if (hours > 0) String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, rest)
    else String.format(Locale.ROOT, "%d:%02d", minutes, rest)
}

/** "128K", in the language's own short form. */
@Composable
internal fun compactText(value: Int): String =
    CompactDecimalFormat.getInstance(appLocale(), CompactDecimalFormat.CompactStyle.SHORT).format(value.toLong())

private const val MINUTES_PER_HOUR = 60
private const val SECONDS_PER_MINUTE = 60
private const val SECONDS_PER_HOUR = 3600
private const val PERCENT = 100
