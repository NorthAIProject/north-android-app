package com.fernandocorreia.khepri.feature.progress.ui.lift

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.abbreviatedDate
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.feature.progress.domain.model.RepRecord
import com.fernandocorreia.khepri.feature.progress.domain.model.RepRecords
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.ui.R as ProgressR
import com.fernandocorreia.khepri.feature.progress.ui.components.BlockContent
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText
import com.fernandocorreia.khepri.feature.progress.ui.components.StatsSection
import com.fernandocorreia.khepri.feature.progress.ui.components.TABULAR
import com.fernandocorreia.khepri.feature.progress.ui.components.weightText

/** The heaviest set at each rep count, asked for only once somebody opens it. */
@Composable
internal fun RecordsSection(
    state: LiftStatsUiState,
    onEvent: (LiftStatsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    StatsSection(
        title = null,
        modifier = modifier.testTag("lift-records"),
        notes = listOf(stringResource(R.string.the_heaviest_set_you_have_done_for_each)),
    ) {
        RecordsHeader(state.recordsOpen, onToggle = { onEvent(LiftStatsEvent.ToggleRecords) })
        if (state.recordsOpen) {
            BlockContent(state.records, "rep-records", onRetry = { onEvent(LiftStatsEvent.RetryRecords) }) {
                Records(it)
            }
        }
    }
}

@Composable
private fun RecordsHeader(open: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onToggle)
            .semantics {
                heading()
                if (open) collapse { onToggle().let { true } } else expand { onToggle().let { true } }
            }
            .testTag("rep-records"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.rep_records),
            style = MaterialTheme.typography.titleMedium,
            color = KhepriTheme.colors.foreground,
            modifier = Modifier.weight(1f),
        )
        Icon(
            painterResource(ProgressR.drawable.ic_expand_more),
            contentDescription = null,
            modifier = Modifier.rotate(if (open) HALF_TURN else 0f),
            tint = KhepriTheme.colors.mutedForeground,
        )
    }
}

@Composable
private fun Records(records: RepRecords) {
    if (records.rows.isEmpty()) {
        BodyText(stringResource(R.string.no_loaded_set_of_12_reps_or_fewer_yet))
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
        records.rows.forEachIndexed { index, row ->
            if (index > 0) HorizontalDivider(color = KhepriTheme.colors.border)
            Record(row, records.units)
        }
    }
}

@Composable
private fun Record(record: RepRecord, units: StatsUnits) {
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md),
    ) {
        BodyText(pluralStringResource(R.plurals.x_reps_2, record.reps, record.reps), Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                units.weightText(record.weightKg),
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = TABULAR),
                color = KhepriTheme.colors.foreground,
            )
            QuietText(abbreviatedDate(record.date, appLocale()))
        }
    }
}

private const val HALF_TURN = 180f
