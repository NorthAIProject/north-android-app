package com.fernandocorreia.khepri.feature.progress.ui.area

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.abbreviatedDate
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.catalogWords
import com.fernandocorreia.khepri.core.ui.isLargeText
import com.fernandocorreia.khepri.core.ui.wholeNumber
import com.fernandocorreia.khepri.feature.progress.domain.model.DatedAmount
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftRecord
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftedExercise
import com.fernandocorreia.khepri.feature.progress.domain.model.Lifting
import com.fernandocorreia.khepri.feature.progress.domain.model.MuscleSets
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.ui.R as ProgressR
import com.fernandocorreia.khepri.feature.progress.ui.block.StatsBlock
import com.fernandocorreia.khepri.feature.progress.ui.components.BlockContent
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.DatedBars
import com.fernandocorreia.khepri.feature.progress.ui.components.EstimatedMax
import com.fernandocorreia.khepri.feature.progress.ui.components.Figure
import com.fernandocorreia.khepri.feature.progress.ui.components.FigureGrid
import com.fernandocorreia.khepri.feature.progress.ui.components.LinkRow
import com.fernandocorreia.khepri.feature.progress.ui.components.MeterRow
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText
import com.fernandocorreia.khepri.feature.progress.ui.components.ValueRow
import com.fernandocorreia.khepri.feature.progress.ui.components.volumeText
import com.fernandocorreia.khepri.feature.progress.ui.components.weight
import com.fernandocorreia.khepri.feature.progress.ui.components.weightText
import kotlin.math.abs

/** Lifting for the window: volume, records, each exercise's best, and sets a muscle. It loads beside the page. */
@Composable
internal fun LiftingSections(
    lifting: StatsBlock<Lifting>,
    units: StatsUnits,
    range: String,
    onRetry: () -> Unit,
    open: (Route) -> Unit,
) {
    val stats = lifting.value
    GroupedSection(Modifier.testTag("area-lifting"), header = stringResource(R.string.lifting)) {
        when {
            stats == null ->
                GroupedRow {
                    Column(Modifier.weight(1f)) { BlockContent(lifting, "area-lifting", onRetry) {} }
                }
            stats.sets == 0 ->
                GroupedRow {
                    BodyText(stringResource(R.string.no_sets_logged_in_this_window_enter_the), quiet = true)
                }
            else -> Totals(stats, units) { open(Route.TrainingStats) }
        }
    }
    if (stats != null && stats.sets > 0) {
        Records(stats.records, units)
        if (stats.weekly.size > 1) WeeklyVolume(stats.weekly, units)
        Exercises(stats.exercises, units) { open(Route.LiftedExercise(it.key, it.name, range)) }
        Muscles(stats.muscles)
    }
}

@Composable
private fun Totals(stats: Lifting, units: StatsUnits, openStats: () -> Unit) {
    FigureGrid(
        listOf(
            Figure(stringResource(R.string.volume), units.volumeText(stats.volumeKg)),
            Figure(stringResource(R.string.sets), wholeNumber(stats.sets.toDouble())),
            Figure(stringResource(R.string.workouts), wholeNumber(stats.workouts.toDouble())),
            Figure(stringResource(R.string.reps), wholeNumber(stats.reps.toDouble())),
        )
    )
    stats.volumeChangePct?.let { pct ->
        GroupedRow {
            QuietText(
                stringResource(
                    if (pct >= 0) R.string.up_x_x_in_volume_on_the_window_before
                    else R.string.down_x_x_in_volume_on_the_window_before,
                    wholeNumber(abs(pct)),
                )
            )
        }
    }
    NavigationRow(
        stringResource(R.string.training_stats),
        onClick = openStats,
        Modifier.testTag("area-training-stats"),
        icon = painterResource(ProgressR.drawable.ic_stats),
    )
}

@Composable
private fun Records(records: List<LiftRecord>, units: StatsUnits) {
    if (records.isEmpty()) return
    val locale = appLocale()
    GroupedSection(Modifier.testTag("area-records"), header = stringResource(R.string.records)) {
        records.forEach { record ->
            ValueRow(
                record.exercise,
                stringResource(R.string.x_8, units.weightText(record.gainKg)),
                note =
                    stringResource(
                        R.string.x_x_x_3,
                        units.weightText(record.weightKg),
                        record.reps,
                        abbreviatedDate(record.date, locale),
                    ),
                valueColor = KhepriTheme.colors.trainText,
            )
        }
    }
}

@Composable
private fun WeeklyVolume(weeks: List<DatedAmount>, units: StatsUnits) {
    val title = stringResource(R.string.weekly_volume)
    GroupedSection(header = title) {
        DatedBars(title, weeks, KhepriTheme.colors.train, value = { units.weight(it) }) { units.volumeText(it) }
    }
}

@Composable
private fun Exercises(exercises: List<LiftedExercise>, units: StatsUnits, onOpen: (LiftedExercise) -> Unit) {
    GroupedSection(Modifier.testTag("area-exercises"), header = stringResource(R.string.exercises)) {
        exercises.forEach { exercise ->
            LinkRow({ onOpen(exercise) }, Modifier.testTag("area-exercise-${exercise.key}")) {
                FlowRow(
                    Modifier.weight(1f),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        BodyText(exercise.name)
                        QuietText(
                            stringResource(
                                R.string.x_sets_best_x,
                                exercise.sets,
                                units.weightText(exercise.bestWeightKg),
                            )
                        )
                    }
                    Column(horizontalAlignment = if (isLargeText()) Alignment.Start else Alignment.End) {
                        EstimatedMax(exercise.bestE1rmKg, units)
                        QuietText(stringResource(R.string.est_1rm))
                    }
                }
            }
        }
    }
}

@Composable
private fun Muscles(muscles: List<MuscleSets>) {
    if (muscles.isEmpty()) return
    val most = muscles.maxOf { it.sets }.coerceAtLeast(1).toDouble()
    GroupedSection(Modifier.testTag("area-muscles"), header = stringResource(R.string.sets_per_muscle)) {
        muscles.forEach {
            MeterRow(catalogWords(it.muscle), it.sets.toString(), it.sets / most, color = KhepriTheme.colors.train)
        }
    }
}
