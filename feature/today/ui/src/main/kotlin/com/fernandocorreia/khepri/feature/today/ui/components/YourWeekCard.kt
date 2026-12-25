package com.fernandocorreia.khepri.feature.today.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fernandocorreia.khepri.core.charts.AreaBar
import com.fernandocorreia.khepri.core.charts.AreaBars
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AreaDay
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.isLargeText
import com.fernandocorreia.khepri.core.ui.wholeNumber
import com.fernandocorreia.khepri.feature.today.domain.model.YourWeek
import com.fernandocorreia.khepri.feature.today.ui.R as TodayR
import java.time.LocalDate

/** iOS `YourWeekCard`: the last seven days as small bars and three numbers. It opens the recap. */
@Composable
fun YourWeekCard(week: YourWeek, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val spoken =
        stringResource(
            R.string.your_week_x_active_days_x_workouts_x,
            week.activeDays,
            week.workouts,
            week.checkIns,
        )
    SurfaceCard(
        modifier
            .clip(RoundedCornerShape(KhepriTheme.radii.large))
            .clickable(onClickLabel = stringResource(R.string.opens_your_recap), role = Role.Button, onClick = onOpen)
            .semantics { contentDescription = spoken }
            .testTag("your-week"),
        contentPadding = 14.dp,
    ) {
        Column(Modifier.clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // The name does not fit beside the numbers once the text is large.
            val isLarge = isLargeText()
            if (isLarge) Eyebrow(stringResource(R.string.your_week))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                AreaBars(
                    week.days.map { AreaBar(it.trained, it.ate, it.checkedIn) },
                    spoken,
                    height = 26.dp,
                    modifier = Modifier.width(64.dp),
                )
                if (!isLarge) Eyebrow(stringResource(R.string.your_week), Modifier.weight(1f))
                Row(
                    if (isLarge) Modifier.weight(1f) else Modifier,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Count(TodayR.drawable.ic_calendar, week.activeDays)
                    Count(TodayR.drawable.ic_workout, week.workouts)
                    Count(TodayR.drawable.ic_mood, week.checkIns)
                }
                Icon(
                    painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = KhepriTheme.colors.mutedForeground,
                )
            }
        }
    }
}

@Composable
private fun Count(icon: Int, value: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(with(LocalDensity.current) { 16.sp.toDp() }),
            tint = KhepriTheme.colors.mutedForeground,
        )
        Text(
            wholeNumber(value.toDouble()),
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Medium,
        )
    }
}

internal val previewWeek =
    YourWeek(
        List(7) { AreaDay(LocalDate.of(2026, 11, 20).plusDays(it.toLong()), it % 2 == 0, it % 4 != 1, it % 3 == 0) },
        activeDays = 6,
        workouts = 4,
        checkIns = 3,
    )

@Preview
@Composable
private fun YourWeekCardPreview() {
    KhepriTheme { YourWeekCard(previewWeek, onOpen = {}) }
}
