package com.fernandocorreia.khepri.feature.progress.ui.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.monthAndYear
import com.fernandocorreia.khepri.feature.progress.domain.model.ChangeDirection
import com.fernandocorreia.khepri.feature.progress.domain.model.MonthlyChanges
import com.fernandocorreia.khepri.feature.progress.domain.model.StatChange
import com.fernandocorreia.khepri.feature.progress.ui.R as ProgressR
import com.fernandocorreia.khepri.feature.progress.ui.components.BlockContent
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.InlineIcon
import com.fernandocorreia.khepri.feature.progress.ui.components.MissingData
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText
import com.fernandocorreia.khepri.feature.progress.ui.components.StatsSection
import com.fernandocorreia.khepri.feature.progress.ui.components.StepTo
import com.fernandocorreia.khepri.feature.progress.ui.components.Stepper

/** What moved in the month shown. The months step whatever became of the block, so one that failed is no dead end. */
@Composable
internal fun ChangesSection(
    state: TrainingStatsUiState,
    onEvent: (TrainingStatsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    StatsSection(stringResource(R.string.what_changed), modifier.testTag("stats-changes")) {
        val month = state.month
        val steps = state.steps
        if (month != null && steps != null) {
            Stepper(
                monthAndYear(month, appLocale()),
                back =
                    StepTo(stringResource(R.string.stats_previous_month)) { onEvent(TrainingStatsEvent.PreviousMonth) },
                on =
                    StepTo(
                        stringResource(R.string.stats_next_month),
                        steps.next?.let { { onEvent(TrainingStatsEvent.NextMonth) } },
                    ),
                tag = "stats-month",
            )
        }
        BlockContent(
            state.changes,
            "stats-changes",
            onRetry = { onEvent(TrainingStatsEvent.Retry(StatsPart.Changes)) },
        ) {
            Changes(it)
        }
    }
}

@Composable
private fun Changes(changes: MonthlyChanges) {
    if (changes.state.isShort) {
        MissingData(changes.needs, changes.read)
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
            changes.items.forEach { Change(it) }
            if (changes.items.isEmpty()) BodyText(changes.read, quiet = true) else QuietText(changes.read)
        }
    }
}

/** A direction, not a verdict: up and down look alike, and the sentence already says which. */
@Composable
private fun Change(change: StatChange) {
    val icon =
        when (change.direction) {
            ChangeDirection.Up -> ProgressR.drawable.ic_arrow_up
            ChangeDirection.Down -> ProgressR.drawable.ic_arrow_down
            ChangeDirection.Other -> ProgressR.drawable.ic_direction_other
        }
    Row(horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
        InlineIcon(icon, Modifier.padding(top = with(LocalDensity.current) { 2.sp.toDp() }))
        BodyText(change.text, Modifier.weight(1f))
    }
}
