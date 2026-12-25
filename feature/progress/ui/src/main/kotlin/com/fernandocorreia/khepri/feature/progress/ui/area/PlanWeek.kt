package com.fernandocorreia.khepri.feature.progress.ui.area

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.isLargeText
import com.fernandocorreia.khepri.feature.progress.domain.model.PlanProgress
import com.fernandocorreia.khepri.feature.progress.domain.model.PlannedDay
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.Meter
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText

/** The plan's days this week, each done or still open, with the count. */
@Composable
internal fun PlanWeek(plan: PlanProgress) {
    GroupedSection(
        Modifier.testTag("area-plan"),
        header = stringResource(R.string.plan_this_week),
        footer = plan.windowSentence,
    ) {
        GroupedRow {
            Meter(
                plan.sentence,
                stringResource(R.string.x_x_9, plan.done, plan.planned),
                plan.done / plan.planned.coerceAtLeast(1).toDouble(),
                Modifier.weight(1f),
            )
        }
        if (isLargeText()) {
            plan.days.forEach { day -> GroupedRow(Modifier.said(day.spoken())) { DayLine(day) } }
        } else {
            GroupedRow(merged = false) {
                plan.days.forEach { day -> DayCell(day, Modifier.weight(1f)) }
            }
        }
    }
}

/** A day of a week with room for all seven side by side. */
@Composable
private fun DayCell(day: PlannedDay, modifier: Modifier = Modifier) {
    val today = if (day.isToday) KhepriTheme.colors.muted else Color.Transparent
    Column(
        modifier
            .background(today, RoundedCornerShape(KhepriTheme.radii.small))
            .padding(vertical = 6.dp)
            .said(day.spoken()),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            day.weekday.take(DAY_LETTERS).uppercase(appLocale()),
            style = MaterialTheme.typography.labelSmall,
            color = if (day.isToday) KhepriTheme.colors.foreground else KhepriTheme.colors.mutedForeground,
            maxLines = 1,
        )
        DayMark(day)
        Text(
            day.focus,
            style = MaterialTheme.typography.labelSmall,
            color = KhepriTheme.colors.mutedForeground,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RowScope.DayLine(day: PlannedDay) {
    DayMark(day)
    Column(Modifier.weight(1f)) {
        BodyText(day.weekday)
        if (day.focus.isNotEmpty()) QuietText(day.focus)
    }
}

@Composable
private fun DayMark(day: PlannedDay) {
    Icon(
        painterResource(if (day.isDone) R.drawable.ic_check_circle else R.drawable.ic_circle),
        contentDescription = null,
        tint = if (day.isDone) KhepriTheme.colors.signal else KhepriTheme.colors.mutedForeground,
        modifier = Modifier.size(20.dp),
    )
}

@Composable
private fun PlannedDay.spoken(): String =
    stringResource(if (isDone) R.string.x_x_completed else R.string.x_x_not_done, weekday, focus)

private fun Modifier.said(spoken: String): Modifier = clearAndSetSemantics { contentDescription = spoken }

private const val DAY_LETTERS = 3
