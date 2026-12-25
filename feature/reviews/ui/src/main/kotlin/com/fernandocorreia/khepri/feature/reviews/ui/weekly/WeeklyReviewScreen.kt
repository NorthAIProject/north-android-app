package com.fernandocorreia.khepri.feature.reviews.ui.weekly

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.ui.HoldSheet
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.ErrorState
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SheetHeader

/**
 * The week that happened, then up to three priorities, the goals in order and how hard to train. A swipe or a tap
 * outside does not close it with something chosen and not saved. Back goes to the step before.
 */
@Composable
fun WeeklyReviewScreen(viewModel: WeeklyReviewViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HoldSheet(
        state.isHeld || (state.review != null && state.step != WeekStep.Week),
        onBack = { viewModel.onEvent(WeeklyReviewEvent.Back) },
    )
    WeeklyReviewContent(state, viewModel::onEvent, modifier)
}

private val WeekStep.title: Int
    @StringRes
    get() =
        when (this) {
            WeekStep.Week -> R.string.the_week
            WeekStep.Priorities -> R.string.priorities
            WeekStep.Goals -> R.string.goals_in_order
            WeekStep.Training -> R.string.training
        }

@Composable
internal fun WeeklyReviewContent(
    state: WeeklyReviewUiState,
    onEvent: (WeeklyReviewEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().imePadding().testTag("weekly-review")) {
        SheetHeader(
            stringResource(state.step.title),
            onCancel = { onEvent(WeeklyReviewEvent.Close) },
            canCancel = !state.saving,
            cancel = stringResource(R.string.close),
            saysTitle = true,
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (val shown = state.page.content) {
                Loadable.Loading ->
                    CircularProgressIndicator(
                        Modifier.align(Alignment.Center).testTag("weekly-loading"),
                        color = KhepriTheme.colors.signal,
                    )
                is Loadable.Failed ->
                    ErrorState(
                        shown.error,
                        onRetry = { onEvent(WeeklyReviewEvent.Retry) },
                        modifier = Modifier.testTag("weekly-failed"),
                        title = stringResource(R.string.could_not_load_2),
                    )
                is Loadable.Content -> Step(state, onEvent)
            }
        }
        if (state.review != null) Footer(state, onEvent)
    }
}

@Composable
private fun Step(state: WeeklyReviewUiState, onEvent: (WeeklyReviewEvent) -> Unit) {
    val review = state.review ?: return
    val draft = state.draft ?: return
    when (state.step) {
        WeekStep.Week -> WeekThatHappened(review)
        WeekStep.Priorities -> PrioritiesStep(draft.priorities, onEvent)
        WeekStep.Goals -> GoalOrderStep(state.goals, onEvent)
        WeekStep.Training -> TrainingStep(draft.volume, review.lighterWeekReason, state.isDone, onEvent)
    }
    // The keyboard of one step does not stay over the next.
    val focus = LocalFocusManager.current
    LaunchedEffect(state.step) { focus.clearFocus() }
}

@Composable
private fun Footer(state: WeeklyReviewUiState, onEvent: (WeeklyReviewEvent) -> Unit) {
    val spacing = KhepriTheme.spacing
    Column(
        Modifier.fillMaxWidth().padding(horizontal = spacing.lg, vertical = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        state.error?.let { ErrorLine(it, "weekly-error") }
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.md), verticalAlignment = Alignment.CenterVertically) {
            if (state.step != WeekStep.Week) {
                OutlinedButton(
                    onClick = { onEvent(WeeklyReviewEvent.Back) },
                    enabled = !state.saving,
                    modifier = Modifier.heightIn(min = 50.dp).testTag("weekly-back"),
                ) {
                    Text(stringResource(R.string.back))
                }
            }
            val button = Modifier.weight(1f)
            when {
                state.step != WeekStep.Training ->
                    ProminentButton(
                        stringResource(R.string.next),
                        { onEvent(WeeklyReviewEvent.Next) },
                        button.testTag("weekly-next"),
                    )
                state.isDone ->
                    ProminentButton(
                        stringResource(R.string.done),
                        { onEvent(WeeklyReviewEvent.Close) },
                        button.testTag("weekly-done"),
                    )
                else ->
                    ProminentButton(
                        stringResource(R.string.save_the_week),
                        { onEvent(WeeklyReviewEvent.Save) },
                        button.testTag("weekly-save"),
                        loading = state.saving,
                    )
            }
        }
    }
}

@Preview
@Composable
private fun WeeklyReviewPreview() {
    KhepriTheme { WeeklyReviewContent(previewWeek, onEvent = {}) }
}
