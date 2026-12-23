package com.fernandocorreia.khepri.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.stringResource

/** "7h 13m", or "45m" under an hour, as iOS and the web write it. */
@Composable
@ReadOnlyComposable
public fun durationText(minutes: Int): String {
    val hours = minutes / MINUTES_PER_HOUR
    val rest = minutes % MINUTES_PER_HOUR
    return if (hours == 0) stringResource(R.string.x_m, rest) else stringResource(R.string.x_h_x_m, hours, rest)
}

private const val MINUTES_PER_HOUR = 60
