package com.fernandocorreia.khepri.feature.progress.ui.lift

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.charts.MarkedLineChart
import com.fernandocorreia.khepri.core.charts.MarkedPoint
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.dayAndMonth
import com.fernandocorreia.khepri.core.ui.upToOneDecimal
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftHistory
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftPoint
import com.fernandocorreia.khepri.feature.progress.domain.model.PlanRevision
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.ChartKeys
import com.fernandocorreia.khepri.feature.progress.ui.components.EstimatedMax
import com.fernandocorreia.khepri.feature.progress.ui.components.KeyMark
import com.fernandocorreia.khepri.feature.progress.ui.components.LiftState
import com.fernandocorreia.khepri.feature.progress.ui.components.MissingData
import com.fernandocorreia.khepri.feature.progress.ui.components.PlanChanges
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText
import com.fernandocorreia.khepri.feature.progress.ui.components.drawnPoints
import com.fernandocorreia.khepri.feature.progress.ui.components.latest
import com.fernandocorreia.khepri.feature.progress.ui.components.planRules
import com.fernandocorreia.khepri.feature.progress.ui.components.weight
import com.fernandocorreia.khepri.feature.progress.ui.components.weightText
import com.fernandocorreia.khepri.feature.progress.ui.components.weightUnit
import com.fernandocorreia.khepri.feature.progress.ui.stats.sentences

/** How a lift reads and its line, or what is missing before it has one. */
@Composable
internal fun LiftLine(
    lift: LiftHistory,
    revisions: List<PlanRevision>,
    units: StatsUnits,
    modifier: Modifier = Modifier,
) {
    if (!lift.showsLine && lift.state.isShort) {
        MissingData(lift.needs, lift.read, modifier)
        return
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            LiftState(lift)
            lift.latest?.let { Latest(it, units) }
        }
        BodyText(lift.read)
        val points = lift.drawnPoints
        if (points.size > 1) {
            StrengthChart(lift, points, revisions, units)
            ChartKeys(
                buildList {
                    if (points.any { it.isRecord }) add(KeyMark.Dot to stringResource(R.string.record_day))
                    if (revisions.isNotEmpty()) add(KeyMark.Rule to stringResource(R.string.plan_changed))
                }
            )
            if (revisions.isNotEmpty()) PlanChanges(revisions, Modifier.testTag("lift-plan-changes"))
        } else {
            BodyText(stringResource(R.string.too_few_sessions_in_this_window_to_draw), quiet = true)
        }
    }
}

@Composable
private fun Latest(point: LiftPoint, units: StatsUnits) {
    FlowRow(
        Modifier.semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        QuietText(stringResource(R.string.est_1rm))
        EstimatedMax(point.e1rmKg, units)
    }
}

/** The best estimated max of each training day, ringed on record days, with a dashed rule where the plan changed. */
@Composable
private fun StrengthChart(
    lift: LiftHistory,
    points: List<LiftPoint>,
    revisions: List<PlanRevision>,
    units: StatsUnits,
) {
    val locale = appLocale()
    val range =
        stringResource(
            R.string.range_x_to_y,
            units.weightText(points.minOf { it.e1rmKg }),
            units.weightText(points.maxOf { it.e1rmKg }),
        )
    Column {
        QuietText(units.weightUnit())
        MarkedLineChart(
            points.map { MarkedPoint(it.date, units.weight(it.e1rmKg), it.isRecord) },
            description = sentences(listOf(stringResource(R.string.estimated_max_by_day), lift.read, range)),
            dateLabel = { dayAndMonth(it, locale) },
            valueLabel = { upToOneDecimal(it, locale) },
            modifier = Modifier.fillMaxWidth().height(220.dp),
            color = KhepriTheme.colors.train,
            rules = planRules(revisions, points.first().date, points.last().date),
        )
    }
}
