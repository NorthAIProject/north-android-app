package com.fernandocorreia.khepri.feature.progress.ui.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.charts.BandBarChart
import com.fernandocorreia.khepri.core.charts.BandBarRow
import com.fernandocorreia.khepri.core.charts.PairedBar
import com.fernandocorreia.khepri.core.charts.PairedBars
import com.fernandocorreia.khepri.core.charts.ValueBand
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.dayAndMonth
import com.fernandocorreia.khepri.core.ui.upToOneDecimal
import com.fernandocorreia.khepri.feature.progress.domain.model.BalancePair
import com.fernandocorreia.khepri.feature.progress.domain.model.MuscleDose
import com.fernandocorreia.khepri.feature.progress.domain.model.PairSide
import com.fernandocorreia.khepri.feature.progress.domain.model.TrainingBalance
import com.fernandocorreia.khepri.feature.progress.ui.components.BlockContent
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.ChartKeys
import com.fernandocorreia.khepri.feature.progress.ui.components.KeyMark
import com.fernandocorreia.khepri.feature.progress.ui.components.MissingData
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText
import com.fernandocorreia.khepri.feature.progress.ui.components.StatsSection
import com.fernandocorreia.khepri.feature.progress.ui.components.StepTo
import com.fernandocorreia.khepri.feature.progress.ui.components.Stepper
import java.time.LocalDate

/** Where the sets went. One request feeds three sections; until it has something to say it is one. */
@Composable
internal fun BalanceSections(
    state: TrainingStatsUiState,
    onEvent: (TrainingStatsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val balance = state.balance.value?.takeUnless { it.state.isShort }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xl)) {
        StatsSection(
            stringResource(R.string.sets_against_the_plan),
            Modifier.testTag("stats-muscles"),
            notes = if (balance == null) emptyList() else listOf(stringResource(R.string.stats_assisting_muscles)),
        ) {
            BlockContent(
                state.balance,
                "stats-balance",
                onRetry = { onEvent(TrainingStatsEvent.Retry(StatsPart.Balance)) },
            ) {
                if (it.state.isShort) MissingData(it.needs, it.read)
                else Muscles(it, it.shownWeek(state.pickedWeek), onEvent)
            }
        }
        if (balance != null) {
            if (balance.pairs.isNotEmpty()) Pairs(balance.pairs)
            LoadSection(balance.load)
        }
    }
}

/** The sentence is about the last finished week, whichever week is stepped to under it. */
@Composable
private fun Muscles(balance: TrainingBalance, shown: ShownWeek?, onEvent: (TrainingStatsEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
        BodyText(balance.read)
        if (shown == null) return@Column
        Stepper(
            weekLabel(shown),
            back = StepTo(stringResource(R.string.stats_previous_week), shown.previous?.let { showWeek(it, onEvent) }),
            on = StepTo(stringResource(R.string.stats_next_week), shown.next?.let { showWeek(it, onEvent) }),
            tag = "stats-week",
        )
        val muscles = shown.week.shownMuscles
        if (muscles.isEmpty()) {
            BodyText(stringResource(R.string.nothing_planned_or_trained_in_this_week), quiet = true)
        } else {
            ChartKeys(
                buildList {
                    add(KeyMark.Filled to stringResource(R.string.sets_done))
                    if (muscles.any { it.band != null }) add(KeyMark.Band to stringResource(R.string.planned_range))
                    if (muscles.any { it.previousSets > 0 }) add(KeyMark.Tick to stringResource(R.string.week_before))
                }
            )
            BandBarChart(muscles.map { muscleRow(it) }, scaleMax = balance.setsScale)
        }
    }
}

private fun showWeek(monday: LocalDate, onEvent: (TrainingStatsEvent) -> Unit): () -> Unit = {
    onEvent(TrainingStatsEvent.ShowWeek(monday))
}

@Composable
private fun weekLabel(shown: ShownWeek): String =
    when (shown.name) {
        WeekName.Running -> stringResource(R.string.this_week_so_far_2)
        WeekName.LastFinished -> stringResource(R.string.last_week)
        WeekName.Earlier -> stringResource(R.string.stats_week_of_x, dayAndMonth(shown.week.weekStart, appLocale()))
    }

@Composable
private fun muscleRow(dose: MuscleDose): BandBarRow {
    val locale = appLocale()
    val sets = upToOneDecimal(dose.sets, locale)
    val band = dose.band
    val range =
        when {
            band != null ->
                stringResource(R.string.plan_x_x, upToOneDecimal(band.low, locale), upToOneDecimal(band.high, locale))
            dose.isOutsidePlan -> stringResource(R.string.not_in_the_plan)
            else -> null
        }
    val spoken =
        listOfNotNull(
            dose.label,
            stringResource(R.string.sets_done_x, sets),
            range,
            stringResource(R.string.week_before_x, upToOneDecimal(dose.previousSets, locale)),
        )
    return BandBarRow(
        label = dose.label,
        value = dose.sets,
        valueText = listOfNotNull(sets, range).joinToString(" · "),
        description = sentences(spoken),
        band = band?.let { ValueBand(it.low, it.high) },
        previous = dose.previousSets.takeIf { it > 0 },
    )
}

/** Two sides on one scale, drawn alike, with the server's sentence under them. */
@Composable
private fun Pairs(pairs: List<BalancePair>) {
    StatsSection(stringResource(R.string.balance), Modifier.testTag("stats-pairs")) {
        pairs.forEachIndexed { index, pair ->
            if (index > 0) HorizontalDivider(color = KhepriTheme.colors.border)
            val a = pairedBar(pair.a)
            val b = pairedBar(pair.b)
            PairedBars(a, b, description = sentences(listOf(a, b).map { "${it.label}: ${it.valueText}" }))
            QuietText(pair.read)
        }
    }
}

@Composable
private fun pairedBar(side: PairSide) =
    PairedBar(side.label, side.sets.toDouble(), pluralStringResource(R.plurals.x_sets, side.sets, side.sets))
