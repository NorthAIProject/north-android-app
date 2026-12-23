package com.fernandocorreia.khepri.feature.training.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.timeOfDay
import com.fernandocorreia.khepri.feature.training.domain.model.DayStatus
import com.fernandocorreia.khepri.feature.training.ui.R as TrainingR
import java.time.LocalTime

/**
 * One session in a list: the weekday with its Completed or Next badge and what it trains, then its start time and
 * exercise count, which move under the text when it is large.
 */
@Composable
internal fun SessionRow(
    weekday: String,
    status: DayStatus?,
    detail: String,
    startTime: LocalTime?,
    exerciseCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GroupedRow(modifier, onClick = onClick) {
        val stacked = LocalDensity.current.fontScale >= LARGE_TEXT
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Heading(weekday, status)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = KhepriTheme.colors.mutedForeground)
            if (stacked) Facts(startTime, exerciseCount, Alignment.Start)
        }
        if (!stacked) Facts(startTime, exerciseCount, Alignment.End)
        Icon(
            painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = KhepriTheme.colors.mutedForeground,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun Heading(weekday: String, status: DayStatus?) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            weekdayName(weekday, appLocale()),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        when (status) {
            DayStatus.Completed ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painterResource(TrainingR.drawable.ic_check_circle),
                        contentDescription = null,
                        tint = KhepriTheme.colors.mutedForeground,
                        modifier = Modifier.size(14.dp),
                    )
                    Eyebrow(stringResource(R.string.completed))
                }
            DayStatus.Next -> Eyebrow(stringResource(R.string.next), color = KhepriTheme.colors.signal)
            null -> Unit
        }
    }
}

@Composable
private fun Facts(startTime: LocalTime?, exerciseCount: Int, alignment: Alignment.Horizontal) {
    Column(horizontalAlignment = alignment, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (startTime != null) Text(timeOfDay(startTime), style = MaterialTheme.typography.bodyMedium)
        Text(
            pluralStringResource(R.plurals.x_exercises, exerciseCount, exerciseCount),
            style = MaterialTheme.typography.bodySmall,
            color = KhepriTheme.colors.mutedForeground,
        )
    }
}

private const val LARGE_TEXT = 1.5f
