package com.fernandocorreia.khepri.feature.progress.ui.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.charts.LoadBars
import com.fernandocorreia.khepri.core.charts.WeekLoad
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.dayAndMonth
import com.fernandocorreia.khepri.core.ui.upToOneDecimal
import com.fernandocorreia.khepri.feature.progress.domain.model.LoadPosition
import com.fernandocorreia.khepri.feature.progress.domain.model.WeeklyLoad
import com.fernandocorreia.khepri.feature.progress.ui.R as ProgressR
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.ChartKeys
import com.fernandocorreia.khepri.feature.progress.ui.components.InlineIcon
import com.fernandocorreia.khepri.feature.progress.ui.components.KeyMark
import com.fernandocorreia.khepri.feature.progress.ui.components.MissingData
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText
import com.fernandocorreia.khepri.feature.progress.ui.components.StatsSection

/** Working sets a week against the person's own usual week. */
@Composable
internal fun LoadSection(load: WeeklyLoad, modifier: Modifier = Modifier) {
    StatsSection(stringResource(R.string.sets_per_week), modifier.testTag("stats-load")) {
        if (load.state.isShort) {
            MissingData(load.needs, load.read)
        } else {
            BodyText(load.read)
            Position(load.position)
            if (load.weekly.isNotEmpty()) {
                LoadChart(load)
                ChartKeys(
                    buildList {
                        add(KeyMark.Filled to stringResource(R.string.working_sets))
                        add(KeyMark.Hatched to stringResource(R.string.this_week_so_far_2))
                        if (load.usualWeeks.isNotEmpty()) {
                            add(KeyMark.UsualLine to stringResource(R.string.your_usual_week))
                        }
                    }
                )
            }
        }
    }
}

/** Above and below are only places: neither is coloured. */
@Composable
private fun Position(position: LoadPosition) {
    val (text, icon) =
        when (position) {
            LoadPosition.Above -> R.string.above_your_usual to ProgressR.drawable.ic_arrow_up
            LoadPosition.Below -> R.string.below_your_usual to ProgressR.drawable.ic_arrow_down
            LoadPosition.Steady -> R.string.within_your_usual to null
            LoadPosition.None -> return
        }
    Row(
        horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { InlineIcon(it) }
        QuietText(stringResource(text))
    }
}

@Composable
private fun LoadChart(load: WeeklyLoad) {
    val locale = appLocale()
    val thisWeek = stringResource(R.string.this_week)
    val soFar = stringResource(R.string.this_week_so_far_2)
    val usual = load.usualWeeks.associate { it.weekStart to it.baseline }
    val running = load.weekly.last()
    val spokenWeeks =
        load.weekly.map { week ->
            val name = if (week == running) soFar else dayAndMonth(week.weekStart, locale)
            "$name: ${pluralStringResource(R.plurals.x_sets, week.sets, week.sets)}"
        }
    LoadBars(
        load.weekly.map { week ->
            WeekLoad(
                if (week == running) thisWeek else dayAndMonth(week.weekStart, locale),
                week.sets.toDouble(),
                usual[week.weekStart],
            )
        },
        description = sentences(listOf(stringResource(R.string.working_sets_by_week), load.read) + spokenWeeks),
        valueLabel = { upToOneDecimal(it, locale) },
        modifier = Modifier.fillMaxWidth().height(180.dp),
    )
}
