package com.fernandocorreia.khepri.feature.progress.ui.check

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.abbreviatedDate
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyComposition
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressCheck
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.ui.R as ProgressR
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText

/** What the latest check came to, in short, and the ways to all of it and to how it moves. */
@Composable
internal fun LatestSection(
    check: ProgressCheck,
    units: StatsUnits,
    onEvent: (ProgressCheckEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    GroupedSection(
        modifier.testTag("progress-latest"),
        header = stringResource(R.string.progress_latest),
    ) {
        check.composition?.let { Summary(it, units) }
        NavigationRow(
            stringResource(R.string.progress_latest_view),
            onClick = { onEvent(ProgressCheckEvent.Open(check.id)) },
            detail = abbreviatedDate(check.measuredOn, appLocale()),
            modifier = Modifier.testTag("progress-latest-view"),
        )
        NavigationRow(
            stringResource(R.string.progress_trends),
            onClick = { onEvent(ProgressCheckEvent.Trends) },
            icon = painterResource(ProgressR.drawable.ic_timeline),
            modifier = Modifier.testTag("progress-trends"),
        )
    }
}

@Composable
private fun Summary(composition: BodyComposition, units: StatsUnits) {
    val figures = composition.figures(units).filter { it.isShort }
    val fat = composition.bodyFat
    if (fat == null && figures.isEmpty()) return
    GroupedRow {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
            if (fat != null) {
                Column {
                    QuietText(stringResource(R.string.progress_fat_title))
                    Text(
                        fat.range.percentText(appLocale()),
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.testTag("progress-latest-range"),
                    )
                    fat.confidence?.let { QuietText(stringResource(it.label)) }
                }
            }
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xl),
                verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md),
                itemVerticalAlignment = Alignment.Top,
            ) {
                figures.forEach { FigureTile(it) }
            }
            if (composition.bmiBand != null) QuietText(stringResource(R.string.progress_bmi_note))
        }
    }
}

/** One number the server worked out, under its name. */
@Composable
internal fun FigureTile(figure: Figure, modifier: Modifier = Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}) {
        QuietText(stringResource(figure.label))
        Text(figure.value, style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"))
        figure.note?.let { QuietText(it) }
    }
}
