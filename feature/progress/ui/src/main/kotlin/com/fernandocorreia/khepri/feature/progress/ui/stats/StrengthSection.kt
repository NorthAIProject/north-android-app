package com.fernandocorreia.khepri.feature.progress.ui.stats

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.charts.TrendLineChart
import com.fernandocorreia.khepri.core.charts.TrendPoint
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.isLargeText
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftHistory
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftPoint
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.domain.model.StrengthStats
import com.fernandocorreia.khepri.feature.progress.ui.R as ProgressR
import com.fernandocorreia.khepri.feature.progress.ui.components.BlockContent
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.EstimatedMax
import com.fernandocorreia.khepri.feature.progress.ui.components.LiftState
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText
import com.fernandocorreia.khepri.feature.progress.ui.components.StatsSection
import com.fernandocorreia.khepri.feature.progress.ui.components.drawnPoints
import com.fernandocorreia.khepri.feature.progress.ui.components.latest
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
internal fun StrengthSection(
    state: TrainingStatsUiState,
    onEvent: (TrainingStatsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val notes =
        if (state.strength.value?.lifts.isNullOrEmpty()) emptyList()
        else
            listOf(
                stringResource(R.string.each_lifts_estimated_max_over_the_last),
                stringResource(R.string.the_trend_is_read_over_the_last_eight),
            )
    StatsSection(stringResource(R.string.strength), modifier.testTag("stats-strength"), notes) {
        BlockContent(
            state.strength,
            "stats-strength",
            onRetry = { onEvent(TrainingStatsEvent.Retry(StatsPart.Strength)) },
        ) { strength ->
            Lifts(strength, onOpen = { onEvent(TrainingStatsEvent.OpenLift(it.key, it.name)) })
        }
    }
}

@Composable
private fun Lifts(strength: StrengthStats, onOpen: (LiftHistory) -> Unit) {
    if (strength.lifts.isEmpty()) {
        BodyText(stringResource(R.string.no_lifts_logged_yet_enter_the_weight_of))
        return
    }
    Column {
        strength.lifts.forEachIndexed { index, lift ->
            if (index > 0) HorizontalDivider(color = KhepriTheme.colors.border)
            LiftRow(lift, strength.units, onOpen = { onOpen(lift) })
        }
    }
}

/** A lift's name and state, its line over the window and its last estimate; the numbers go under it at large text. */
@Composable
private fun LiftRow(lift: LiftHistory, units: StatsUnits, onOpen: () -> Unit) {
    val spacing = KhepriTheme.spacing
    val large = isLargeText()
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onOpen)
            .semantics(mergeDescendants = true) {}
            .testTag("stats-lift-${lift.key}")
            .padding(vertical = spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            Text(lift.name, style = MaterialTheme.typography.bodyLarge, color = KhepriTheme.colors.foreground)
            LiftState(lift)
            if (large) LiftNumbers(lift, units)
        }
        if (!large) LiftNumbers(lift, units)
        Icon(
            painterResource(ProgressR.drawable.ic_chevron_right),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = KhepriTheme.colors.mutedForeground,
        )
    }
}

@Composable
private fun LiftNumbers(lift: LiftHistory, units: StatsUnits) {
    val large = isLargeText()
    Row(
        horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val points = lift.drawnPoints
        if (lift.showsLine && points.size > 1) SmallLine(points.map { it.toTrendPoint() })
        lift.latest?.let {
            Column(
                Modifier.widthIn(min = if (large) 0.dp else NUMBERS_WIDTH),
                horizontalAlignment = if (large) Alignment.Start else Alignment.End,
            ) {
                EstimatedMax(it.e1rmKg, units)
                QuietText(stringResource(R.string.est_1rm))
            }
        }
    }
}

/** A line with no numbers of its own beside the number it leads to; accessibility services read only that number. */
@Composable
internal fun SmallLine(points: List<TrendPoint>, modifier: Modifier = Modifier) {
    TrendLineChart(
        points,
        rangeLabel = { _, _ -> "" },
        modifier = modifier.size(width = 72.dp, height = 32.dp).clearAndSetSemantics {},
        keepsLevel = true,
        color = KhepriTheme.colors.train,
    )
}

private fun LiftPoint.toTrendPoint() = trendPoint(date, e1rmKg)

/** A day's value for a line spaced by time. Every day is taken at the same hour, so no zone comes into it. */
internal fun trendPoint(date: LocalDate, value: Double): TrendPoint =
    TrendPoint(date.atStartOfDay(ZoneOffset.UTC).toInstant(), value)

/** Room for "140 kg" and its caption, so the lines above one another start and end alike. */
private val NUMBERS_WIDTH = 56.dp
