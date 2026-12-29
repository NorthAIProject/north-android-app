package com.fernandocorreia.khepri.feature.progress.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.InlineIcon
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.dayAndMonth
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftHistory
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftPoint
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftStatus
import com.fernandocorreia.khepri.feature.progress.domain.model.PlanRevision
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.ui.R as ProgressR

/** The days worth a place on a line: an estimate of 0 is a day with none, not a max of nothing. */
internal val LiftHistory.drawnPoints: List<LiftPoint>
    get() = points.filter { it.e1rmKg > 0 }

/** The last day's estimate, for a lift with enough behind it to say one. */
internal val LiftHistory.latest: LiftPoint?
    get() = points.lastOrNull()?.takeIf { showsLine || !state.isShort }

/**
 * A lift's state in the server's words. The arrow only repeats it, and none is coloured as good or bad; a state this
 * build does not know goes without.
 */
@Composable
internal fun LiftState(lift: LiftHistory, modifier: Modifier = Modifier) {
    val icon =
        when (lift.status) {
            LiftStatus.Progressing -> ProgressR.drawable.ic_status_up
            LiftStatus.Holding,
            LiftStatus.Plateau -> ProgressR.drawable.ic_status_level
            LiftStatus.Sliding -> ProgressR.drawable.ic_status_down
            LiftStatus.Insufficient,
            LiftStatus.Other -> null
        }
    Row(modifier, Arrangement.spacedBy(KhepriTheme.spacing.xs), Alignment.CenterVertically) {
        icon?.let { InlineIcon(it) }
        QuietText(lift.statusText)
    }
}

/** "140 kg", or a dash for an estimate of 0. */
@Composable
internal fun EstimatedMax(kg: Double, units: StatsUnits, modifier: Modifier = Modifier) {
    val none = stringResource(R.string.no_estimate)
    Text(
        if (kg > 0) units.weightText(kg) else NO_VALUE,
        modifier = if (kg > 0) modifier else modifier.semantics { contentDescription = none },
        style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = TABULAR),
        color = KhepriTheme.colors.foreground,
    )
}

/** The days the plan changed, in the server's words, under a chart that marks them. */
@Composable
internal fun PlanChanges(revisions: List<PlanRevision>, modifier: Modifier = Modifier) {
    val locale = appLocale()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
        revisions.forEach { revision ->
            FlowRow(
                Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(revision.text, style = MaterialTheme.typography.bodySmall, color = KhepriTheme.colors.foreground)
                QuietText(dayAndMonth(revision.date, locale))
            }
        }
    }
}

/** Where a number would be, with nothing to count. */
internal const val NO_VALUE = "–"
internal const val TABULAR = "tnum"
