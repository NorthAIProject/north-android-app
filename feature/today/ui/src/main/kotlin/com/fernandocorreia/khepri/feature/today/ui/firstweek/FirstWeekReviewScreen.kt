package com.fernandocorreia.khepri.feature.today.ui.firstweek

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.DoneHeader
import com.fernandocorreia.khepri.core.ui.ErrorState
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.Unread
import com.fernandocorreia.khepri.feature.today.ui.R as TodayR

@Composable
fun FirstWeekReviewScreen(viewModel: FirstWeekReviewViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    FirstWeekReviewContent(state, viewModel::onEvent, modifier)
}

/** iOS `FirstWeekReviewFlow`: the week looked back on, then where to go from here. */
@Composable
internal fun FirstWeekReviewContent(
    state: Loadable<FirstWeekReviewed>,
    onEvent: (FirstWeekReviewEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().testTag("first-week-review")) {
        DoneHeader(
            stringResource(R.string.your_first_week),
            { onEvent(FirstWeekReviewEvent.Done) },
            "first-week-review-done",
        )
        when (state) {
            Loadable.Loading -> Unread(null, "first-week-review", onRetry = {})
            is Loadable.Failed -> ErrorState(state.error, onRetry = { onEvent(FirstWeekReviewEvent.Retry) })
            is Loadable.Content ->
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(KhepriTheme.spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Review(state.value)
                    WhatNext(onOpen = { onEvent(FirstWeekReviewEvent.Open(it)) })
                }
        }
    }
}

@Composable
private fun Review(review: FirstWeekReviewed) {
    SurfaceCard(contentPadding = 16.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Eyebrow(stringResource(R.string.x_of_x_days_done, review.daysDone, review.totalDays))
            Text(
                review.text,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.testTag("first-week-review-text"),
            )
        }
    }
}

@Composable
private fun WhatNext(onOpen: (NextStep) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            stringResource(R.string.what_next),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(R.string.the_rest_of_rumosol_is_open_now_pick_one),
            style = MaterialTheme.typography.bodyMedium,
            color = KhepriTheme.colors.mutedForeground,
        )
        GroupedSection {
            NextStep.entries.forEach { next ->
                val row = next.row()
                NavigationRow(
                    stringResource(row.title),
                    onClick = { onOpen(next) },
                    modifier = Modifier.testTag(row.tag),
                    icon = painterResource(row.icon),
                )
            }
        }
    }
}

private class NextRow(@StringRes val title: Int, @DrawableRes val icon: Int, val tag: String)

private fun NextStep.row(): NextRow =
    when (this) {
        NextStep.Habit -> NextRow(R.string.build_a_habit, TodayR.drawable.ic_care, "next-habit")
        NextStep.Training -> NextRow(R.string.pick_a_training_plan, R.drawable.ic_fitness, "next-training")
        NextStep.Crew -> NextRow(R.string.join_a_crew, TodayR.drawable.ic_crews, "next-crew")
    }

@Preview
@Composable
private fun FirstWeekReviewPreview() {
    KhepriTheme { FirstWeekReviewContent(Loadable.Content(previewReview), onEvent = {}) }
}

internal val previewReview =
    FirstWeekReviewed(
        "Five of seven nights you were in bed on time, and your energy followed: 3 on Monday, 4 by Friday.",
        daysDone = 5,
        totalDays = 7,
    )
