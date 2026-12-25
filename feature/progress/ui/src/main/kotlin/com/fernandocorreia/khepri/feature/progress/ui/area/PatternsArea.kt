package com.fernandocorreia.khepri.feature.progress.ui.area

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.durationText
import com.fernandocorreia.khepri.core.ui.oneDecimal
import com.fernandocorreia.khepri.feature.progress.domain.model.DayGroup
import com.fernandocorreia.khepri.feature.progress.domain.model.PatternFinding
import com.fernandocorreia.khepri.feature.progress.domain.model.PatternsPage
import com.fernandocorreia.khepri.feature.progress.ui.R as ProgressR
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.MeterRow
import com.fernandocorreia.khepri.feature.progress.ui.components.NothingHere
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun PatternsArea(page: PatternsPage) {
    BodyText(stringResource(R.string.how_the_things_you_log_move_together, page.days), quiet = true)
    if (page.findings.isEmpty()) {
        NothingHere(
            ProgressR.drawable.ic_patterns,
            stringResource(R.string.nothing_stands_out_yet),
            stringResource(R.string.patterns_need_at_least_three_days_on),
            Modifier.testTag("area-empty"),
        )
    }
    page.findings.forEach { Finding(it) }
}

/** Two groups of days, each a bar against the larger. */
@Composable
private fun Finding(finding: PatternFinding) {
    val most = maxOf(abs(finding.first.mean), abs(finding.second.mean), 1.0)
    GroupedSection(Modifier.testTag("area-pattern-${finding.key}")) {
        GroupedRow {
            Column(Modifier.weight(1f), Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
                Text(finding.title, style = MaterialTheme.typography.titleMedium)
                BodyText(finding.detail, quiet = true)
            }
        }
        Group(finding, finding.first, most, KhepriTheme.colors.signal)
        Group(finding, finding.second, most, KhepriTheme.colors.mutedForeground)
    }
}

@Composable
private fun Group(finding: PatternFinding, group: DayGroup, most: Double, color: Color) {
    MeterRow(
        stringResource(R.string.x_x_3, group.label, group.days),
        if (finding.isDuration) durationText(group.mean.roundToInt()) else oneDecimal(group.mean) + finding.unit,
        abs(group.mean) / most,
        color = color,
    )
}
