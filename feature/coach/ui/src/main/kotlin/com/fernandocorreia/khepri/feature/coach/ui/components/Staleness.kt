package com.fernandocorreia.khepri.feature.coach.ui.components

import android.text.format.DateFormat
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.stalenessTime
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** What is on screen was fetched at [fetchedAt] and the last load failed ([offline]: no connection). */
data class Staleness(val offline: Boolean, val fetchedAt: Instant, val today: LocalDate, val zone: ZoneId)

/** The line for content fetched at [fetchedAt] after a load that failed with [error]. */
internal fun staleness(error: AppError, fetchedAt: Instant, clock: Clock): Staleness =
    Staleness(error is AppError.Network, fetchedAt, clock.instant().atZone(clock.zone).toLocalDate(), clock.zone)

/** "Offline, showing 23:10": what is on screen is what was stored, and the last load failed. */
@Composable
internal fun StalenessLine(stale: Staleness, modifier: Modifier = Modifier) {
    val time =
        stalenessTime(
            stale.fetchedAt,
            stale.today,
            stale.zone,
            appLocale(),
            DateFormat.is24HourFormat(LocalContext.current),
        )
    Text(
        stringResource(if (stale.offline) R.string.offline_showing_x else R.string.not_updated_showing_x, time),
        style = MaterialTheme.typography.bodySmall,
        color = KhepriTheme.colors.mutedForeground,
        textAlign = TextAlign.Center,
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    )
}
