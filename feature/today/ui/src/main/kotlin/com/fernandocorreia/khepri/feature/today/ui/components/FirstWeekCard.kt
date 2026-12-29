package com.fernandocorreia.khepri.feature.today.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.today.domain.model.FirstWeek
import com.fernandocorreia.khepri.feature.today.domain.model.FirstWeekDay

/** iOS `FirstWeekCard`: the day of a new person's first week, its one small action, and from day seven the review. */
@Composable
internal fun FirstWeekCard(
    week: FirstWeek,
    sending: Boolean,
    error: AppError?,
    onDone: () -> Unit,
    onReview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SurfaceCard(modifier.testTag("first-week-card"), contentPadding = 16.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Eyebrow(
                if (week.isOver) stringResource(R.string.your_first_week_is_done)
                else stringResource(R.string.day_x_of_x, week.day, week.totalDays)
            )
            week.action
                ?.takeUnless { week.isOver || it.isBlank() }
                ?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            if (week.day == week.totalDays) {
                Text(
                    stringResource(R.string.last_day_your_weeks_review_comes_next),
                    style = MaterialTheme.typography.bodySmall,
                    color = KhepriTheme.colors.mutedForeground,
                )
            }
            Dots(week)
            if (week.threeForThree) {
                Text(
                    stringResource(R.string.text_3_of_3_days_you_have_kept_it_every_day),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            error?.let { ErrorLine(it, "first-week-error") }
            if (week.reviewReady) {
                val review = CardAnswer(stringResource(R.string.see_your_week), "first-week-open-review", onReview)
                QuietAnswer(review, enabled = true, Modifier.fillMaxWidth())
            }
            if (week.isUnderWay) {
                if (week.doneToday) CheckedLine(stringResource(R.string.done_for_today))
                else {
                    ProminentButton(
                        stringResource(R.string.done),
                        onDone,
                        Modifier.testTag("first-week-done"),
                        enabled = !sending,
                    )
                }
            }
        }
    }
}

@Composable
private fun Dots(week: FirstWeek) {
    val spoken = stringResource(R.string.x_of_x_days_done, week.doneCount, week.totalDays)
    Row(
        Modifier.clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        week.days.forEach { day ->
            val color =
                if (day.done) KhepriTheme.colors.signal else KhepriTheme.colors.mutedForeground.copy(alpha = OPEN)
            Box(Modifier.size(8.dp).background(color, CircleShape))
        }
    }
}

private const val OPEN = 0.25f

@Preview
@Composable
private fun FirstWeekCardPreview() {
    KhepriTheme {
        FirstWeekCard(
            FirstWeek(
                "active",
                day = 3,
                totalDays = 7,
                days = (1..7).map { FirstWeekDay(it, it < 3) },
                doneToday = false,
                doneCount = 2,
                action = "Log how you slept.",
                review = null,
            ),
            sending = false,
            error = null,
            onDone = {},
            onReview = {},
        )
    }
}
