package com.fernandocorreia.khepri.feature.today.ui.components

import android.text.format.DateFormat
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.stalenessTime
import com.fernandocorreia.khepri.feature.today.ui.today.StaleReason
import com.fernandocorreia.khepri.feature.today.ui.today.Staleness
import java.time.LocalDate

/**
 * "Offline, showing 23:10" after a failed refresh; "Showing Wed 23:10" while yesterday's Today waits for its refresh.
 */
@Composable
fun StalenessLine(stale: Staleness, today: LocalDate, modifier: Modifier = Modifier) {
    val locale = appLocale()
    val use24Hour = DateFormat.is24HourFormat(LocalContext.current)
    val time = stalenessTime(stale.fetchedAt, today, stale.zone, locale, use24Hour)
    Text(
        stringResource(
            when (stale.reason) {
                StaleReason.Offline -> R.string.offline_showing_x
                StaleReason.NotUpdated -> R.string.not_updated_showing_x
                StaleReason.Earlier -> R.string.showing_x
            },
            time,
        ),
        modifier = modifier.fillMaxWidth().testTag("staleness-line"),
        style = MaterialTheme.typography.bodySmall,
        color = KhepriTheme.colors.mutedForeground,
    )
}
