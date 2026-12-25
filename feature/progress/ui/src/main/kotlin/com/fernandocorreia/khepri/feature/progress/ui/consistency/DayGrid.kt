package com.fernandocorreia.khepri.feature.progress.ui.consistency

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.progress.domain.model.ActiveDay
import com.fernandocorreia.khepri.feature.progress.domain.model.Consistency
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText

/** Twelve columns of seven squares, the oldest week first, Monday at the top. TalkBack hears how many were active. */
@Composable
internal fun DayGrid(consistency: Consistency, modifier: Modifier = Modifier) {
    val spoken = stringResource(R.string.x_active_days_in_the_last_twelve_weeks, consistency.activeDays)
    Row(
        modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken },
        Arrangement.spacedBy(GAP),
    ) {
        consistency.weeks.forEach { week ->
            Column(Modifier.weight(1f), Arrangement.spacedBy(GAP)) {
                week.forEach { day ->
                    Box(Modifier.fillMaxWidth().aspectRatio(1f).background(day.color(), RoundedCornerShape(3.dp)))
                }
            }
        }
    }
}

/** What the two shades mean. */
@Composable
internal fun DayKeys(modifier: Modifier = Modifier) {
    FlowRow(modifier, Arrangement.spacedBy(KhepriTheme.spacing.lg)) {
        DayKey(KhepriTheme.colors.signal, stringResource(R.string.trained))
        DayKey(checkedInColor(), stringResource(R.string.checked_in))
    }
}

@Composable
private fun DayKey(color: Color, label: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(10.dp).background(color, RoundedCornerShape(2.dp)))
        QuietText(label)
    }
}

@Composable
private fun ActiveDay.color(): Color =
    when {
        trained -> KhepriTheme.colors.signal
        checkedIn -> checkedInColor()
        else -> KhepriTheme.colors.muted
    }

@Composable private fun checkedInColor(): Color = KhepriTheme.colors.signal.copy(alpha = CHECKED_IN_ALPHA)

private const val CHECKED_IN_ALPHA = 0.45f
private val GAP = 4.dp
